package vn.ishare.workflow.job;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.repository.PostRescanTaskRepository;
import vn.ishare.post.spi.PostAiPort;
import vn.ishare.post.spi.PostAiPort.ModerationResult;
import vn.ishare.post.text.PostContentTextExtractor;
import vn.ishare.workflow.service.impl.ContentRescanApplyTx;
import vn.ishare.workflow.service.impl.ContentRescanApplyTx.ClaimedTask;

@Component
public class ContentRescanJob {

	private static final int BATCH_SIZE = 20;
	private static final long AI_TIMEOUT_SECONDS = 5L;

	private final PostRescanTaskRepository taskRepo;
	private final PostRepository postRepo;
	private final PostAiPort aiPort;
	private final FeatureSwitchService switches;
	private final ContentRescanApplyTx applyTx;
	private final Clock clock;

	public ContentRescanJob(
		PostRescanTaskRepository taskRepo,
		PostRepository postRepo,
		PostAiPort aiPort,
		FeatureSwitchService switches,
		ContentRescanApplyTx applyTx,
		Clock clock) {
		this.taskRepo = taskRepo;
		this.postRepo = postRepo;
		this.aiPort = aiPort;
		this.switches = switches;
		this.applyTx = applyTx;
		this.clock = clock;
	}

	public void runOnce() {
		List<Long> ids = taskRepo.findClaimableIds(clock.instant(), PageRequest.of(0, BATCH_SIZE));
		for (Long taskId : ids) {
			ClaimedTask claimed = applyTx.claimAndReserveAttempt(taskId);
			if (claimed == null) continue;

			boolean aiOn = switches.isOn(ConfigSwitchName.AI_ENABLED)
				&& switches.isOn(ConfigSwitchName.AI_MODERATION);
			if (!aiOn) {
				applyTx.applyResult(claimed.taskId(), new ModerationResult(true, 0.0, null, null), false);
				continue;
			}

			Post snapshot = postRepo.findById(claimed.postId()).orElse(null);
			if (snapshot == null) {
				applyTx.applyResult(claimed.taskId(), new ModerationResult(true, 0.0, null, null), false);
				continue;
			}
			String plain = PostContentTextExtractor.extractPlainText(snapshot.getContent());
			ModerationResult result = callWithTimeout(snapshot.getTitle(), plain, claimed.postId());
			applyTx.applyResult(claimed.taskId(), result, true);
		}
	}

	private @Nullable ModerationResult callWithTimeout(@Nullable String title, String plain, long postId) {
		try {
			return CompletableFuture.supplyAsync(() -> aiPort.moderate(title, plain, postId, null))
				.get(AI_TIMEOUT_SECONDS, TimeUnit.SECONDS);
		} catch (Exception ignored) {
			return null;
		}
	}
}
