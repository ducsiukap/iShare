package vn.ishare.workflow.job;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.service.impl.PostModerationInputReader;
import vn.ishare.post.spi.PostAiPort;
import vn.ishare.post.spi.PostAiPort.ModerationResult;
import vn.ishare.post.spi.PostAiPort.PostModerationInput;
import vn.ishare.workflow.service.impl.PostScanApplyTx;

@Component
public class PostScanJob {

	private static final int BATCH_SIZE = 20;
	private static final long RETRY_DELAY_MS = 2_000L;

	private final PostRepository postRepo;
	private final PostAiPort aiPort;
	private final FeatureSwitchService switches;
	private final PostScanApplyTx applyTx;
	private final PostModerationInputReader inputs;

	public PostScanJob(
		PostRepository postRepo,
		PostAiPort aiPort,
		FeatureSwitchService switches,
		PostScanApplyTx applyTx,
		PostModerationInputReader inputs) {
		this.postRepo = postRepo;
		this.aiPort = aiPort;
		this.switches = switches;
		this.applyTx = applyTx;
		this.inputs = inputs;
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
			PostModerationInput input = inputs.read(postId, scanVersion).orElse(null);
			if (input == null) continue;
			ModerationResult result = moderateWithRetry(input);
			applyTx.apply(postId, scanVersion, result, UUID.randomUUID(), true);
		}
	}

	private @Nullable ModerationResult moderateWithRetry(PostModerationInput input) {
		ModerationResult first = attempt(input);
		if (first != null && first.success()) {
			return first;
		}
		try {
			Thread.sleep(RETRY_DELAY_MS);
		} catch (InterruptedException ignored) {
			Thread.currentThread().interrupt();
			return null;
		}
		return switches.isAiOn(ConfigSwitchName.AI_MODERATION) ? attempt(input) : null;
	}

	private @Nullable ModerationResult attempt(PostModerationInput input) {
		try {
			return aiPort.moderatePost(input);
		} catch (RuntimeException ignored) {
			return null;
		}
	}
}
