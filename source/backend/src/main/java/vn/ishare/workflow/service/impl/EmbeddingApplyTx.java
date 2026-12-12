package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.post.entity.EmbeddingTask;
import vn.ishare.post.entity.EmbeddingTask.TaskStatus;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.EmbeddingTaskRepository;
import vn.ishare.post.repository.PostRepository;

@Service
public class EmbeddingApplyTx {

	private static final int MAX_INITIAL_ATTEMPTS = 2;
	private static final long INITIAL_RETRY_DELAY_SECONDS = 60L;
	private static final long BACKFILL_RETRY_DELAY_SECONDS = 600L;

	private final PostRepository postRepo;
	private final EmbeddingTaskRepository taskRepo;
	private final Clock clock;

	public EmbeddingApplyTx(
		PostRepository postRepo,
		EmbeddingTaskRepository taskRepo,
		Clock clock) {
		this.postRepo = postRepo;
		this.taskRepo = taskRepo;
		this.clock = clock;
	}

	@Transactional
	public void applySuccess(long taskId, long expectedTextVersion, float[] vector) {
		EmbeddingTask task = taskRepo.findById(taskId).orElse(null);
		if (task == null || task.getStatus() == TaskStatus.COMPLETED) {
			return;
		}
		Post post = postRepo.findByIdForUpdate(task.getPostId()).orElse(null);
		if (post == null
			|| post.isPermanentlyDeleted()
			|| post.getPublishState() != PublishState.PUBLISHED) {
			task.complete("SKIPPED_INELIGIBLE");
			taskRepo.save(task);
			return;
		}
		if (post.getTextVersion() != expectedTextVersion) {
			task.complete("STALE_VERSION_FENCED");
			taskRepo.save(task);
			return;
		}
		post.applyEmbedding(expectedTextVersion, vector);
		postRepo.save(post);
		task.complete("OK");
		taskRepo.save(task);
	}

	@Transactional
	public void applyFailure(long taskId, String reason) {
		EmbeddingTask task = taskRepo.findById(taskId).orElse(null);
		if (task == null || task.getStatus() == TaskStatus.COMPLETED) {
			return;
		}
		Instant now = clock.instant();
		if (task.getStatus() == TaskStatus.INITIAL) {
			task.recordInitialFailure(
				now.plusSeconds(INITIAL_RETRY_DELAY_SECONDS),
				MAX_INITIAL_ATTEMPTS,
				reason,
				UUID.randomUUID());
		} else {
			task.recordBackfillFailure(now.plusSeconds(BACKFILL_RETRY_DELAY_SECONDS), reason);
		}
		taskRepo.save(task);
	}
}
