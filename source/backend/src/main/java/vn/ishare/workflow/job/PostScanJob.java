package vn.ishare.workflow.job;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.spi.PostAiPort;
import vn.ishare.post.spi.PostAiPort.ModerationResult;
import vn.ishare.post.text.PostContentTextExtractor;
import vn.ishare.workflow.service.impl.PostScanApplyTx;

@Component
public class PostScanJob {

	private static final int BATCH_SIZE = 20;
	private static final long AI_TIMEOUT_SECONDS = 5L;
	private static final long RETRY_DELAY_MS = 2_000L;

	private final PostRepository postRepo;
	private final PostAiPort aiPort;
	private final FeatureSwitchService switches;
	private final PostScanApplyTx applyTx;

	public PostScanJob(
		PostRepository postRepo,
		PostAiPort aiPort,
		FeatureSwitchService switches,
		PostScanApplyTx applyTx) {
		this.postRepo = postRepo;
		this.aiPort = aiPort;
		this.switches = switches;
		this.applyTx = applyTx;
	}

	public void runOnce() {
		List<Long> ids = postRepo.findPendingScanIds(PageRequest.of(0, BATCH_SIZE));
		for (Long postId : ids) {
			Post snapshot = postRepo.findById(postId).orElse(null);
			if (snapshot == null) continue;
			long scanVersion = snapshot.getScanVersion();
			boolean aiOn = switches.isOn(ConfigSwitchName.AI_ENABLED)
				&& switches.isOn(ConfigSwitchName.AI_MODERATION);
			if (!aiOn) {
				applyTx.apply(postId, scanVersion, new ModerationResult(true, 0.0, null, null), UUID.randomUUID(), false);
				continue;
			}
			String plain = PostContentTextExtractor.extractPlainText(snapshot.getContent());
			ModerationResult result = moderateWithRetry(snapshot.getTitle(), plain, postId);
			applyTx.apply(postId, scanVersion, result, UUID.randomUUID(), true);
		}
	}

	private @Nullable ModerationResult moderateWithRetry(@Nullable String title, String plain, long postId) {
		ModerationResult first = callWithTimeout(title, plain, postId);
		if (first != null && first.success()) {
			return first;
		}
		try {
			Thread.sleep(RETRY_DELAY_MS);
		} catch (InterruptedException ignored) {
			Thread.currentThread().interrupt();
			return null;
		}
		return callWithTimeout(title, plain, postId);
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
