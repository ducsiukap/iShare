package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.entity.EmbeddingTask;
import vn.ishare.post.entity.EmbeddingTask.TaskStatus;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.EmbeddingTaskRepository;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.service.interfaces.PostEmbeddingService;
import vn.ishare.post.spi.PostAiPort;
import vn.ishare.post.text.PostContentTextExtractor;
import vn.ishare.workflow.service.interfaces.EmbeddingWorkflow;

@Service
public class EmbeddingWorkflowImpl implements EmbeddingWorkflow {

	private static final int BATCH_SIZE = 20;
	private static final int EXPECTED_DIMENSION = 1536;
	private static final long LEASE_SECONDS = 60L;

	private final PostRepository postRepo;
	private final EmbeddingTaskRepository taskRepo;
	private final PostEmbeddingService embeddingService;
	private final PostAiPort aiPort;
	private final FeatureSwitchService switches;
	private final EmbeddingApplyTx applyTx;
	private final TransactionTemplate txTemplate;
	private final Clock clock;

	public EmbeddingWorkflowImpl(
		PostRepository postRepo,
		EmbeddingTaskRepository taskRepo,
		PostEmbeddingService embeddingService,
		PostAiPort aiPort,
		FeatureSwitchService switches,
		EmbeddingApplyTx applyTx,
		PlatformTransactionManager txManager,
		Clock clock) {
		this.postRepo = postRepo;
		this.taskRepo = taskRepo;
		this.embeddingService = embeddingService;
		this.aiPort = aiPort;
		this.switches = switches;
		this.applyTx = applyTx;
		this.txTemplate = new TransactionTemplate(txManager);
		this.clock = clock;
	}

	@Override
	public void runInitialCycle() {
		if (!isAiSearchEnabled()) {
			return;
		}
		enqueueMissingInitialTasks();
		processClaimedTasks(TaskStatus.INITIAL);
	}

	@Override
	public void runBackfillCycle() {
		if (!isAiSearchEnabled()) {
			return;
		}
		processClaimedTasks(TaskStatus.BACKFILL);
	}

	private boolean isAiSearchEnabled() {
		return switches.isOn(ConfigSwitchName.AI_ENABLED)
			&& switches.isOn(ConfigSwitchName.AI_SEARCH);
	}

	private void enqueueMissingInitialTasks() {
		txTemplate.executeWithoutResult(status -> {
			List<Long> candidateIds = postRepo.findEmbeddingCandidateIds(PageRequest.of(0, BATCH_SIZE));
			for (Long postId : candidateIds) {
				Post post = postRepo.findById(postId).orElse(null);
				if (post != null
					&& post.getPublishState() == PublishState.PUBLISHED
					&& !post.isPermanentlyDeleted()
					&& post.isNeedsEmbedding()) {
					embeddingService.markNeeded(post);
				}
			}
		});
	}

	private void processClaimedTasks(TaskStatus status) {
		List<ClaimedWork> batch = txTemplate.execute(tx -> {
			Instant now = clock.instant();
			Instant leaseUntil = now.plusSeconds(LEASE_SECONDS);
			List<EmbeddingTask> claimable = taskRepo.findClaimable(status, now, PageRequest.of(0, BATCH_SIZE));
			return claimable.stream()
				.map(task -> {
					task.claim(UUID.randomUUID().toString(), leaseUntil);
					taskRepo.save(task);
					Post post = postRepo.findById(task.getPostId()).orElse(null);
					if (post == null
						|| post.isPermanentlyDeleted()
						|| post.getPublishState() != PublishState.PUBLISHED
						|| !post.isNeedsEmbedding()) {
						task.complete("SKIPPED_INELIGIBLE");
						taskRepo.save(task);
						return null;
					}
					return new ClaimedWork(
						task.getId(),
						task.getTextVersion(),
						post.getTitle(),
						PostContentTextExtractor.extractPlainText(post.getContent()));
				})
				.filter(w -> w != null)
				.toList();
		});
		if (batch == null) {
			return;
		}
		for (ClaimedWork work : batch) {
			try {
				float[] vector = aiPort.embed(work.title(), work.plainBody());
				if (!isValidVector(vector)) {
					applyTx.applyFailure(work.taskId(), "INVALID_VECTOR");
					continue;
				}
				applyTx.applySuccess(work.taskId(), work.textVersion(), vector);
			} catch (RuntimeException ex) {
				applyTx.applyFailure(work.taskId(), "PROVIDER_ERROR");
			}
		}
	}

	private static boolean isValidVector(float @Nullable [] vector) {
		if (vector == null || vector.length != EXPECTED_DIMENSION) {
			return false;
		}
		for (float v : vector) {
			if (!Float.isFinite(v)) {
				return false;
			}
		}
		return true;
	}

	private record ClaimedWork(long taskId, long textVersion, @Nullable String title, String plainBody) {}
}
