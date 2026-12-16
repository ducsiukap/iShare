package vn.ishare.workflow.job;

import java.time.Clock;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.repository.PostRescanTaskRepository;
import vn.ishare.post.service.impl.PostModerationInputReader;
import vn.ishare.post.spi.PostAiPort;
import vn.ishare.post.spi.PostAiPort.ModerationResult;
import vn.ishare.post.spi.PostAiPort.PostModerationInput;
import vn.ishare.workflow.service.impl.ContentRescanApplyTx;
import vn.ishare.workflow.service.impl.ContentRescanApplyTx.ClaimedTask;

@Component
public class ContentRescanJob {

	private static final int BATCH_SIZE = 20;

	private final PostRescanTaskRepository taskRepo;
	private final PostModerationInputReader inputs;
	private final PostAiPort aiPort;
	private final FeatureSwitchService switches;
	private final ContentRescanApplyTx applyTx;
	private final Clock clock;

	public ContentRescanJob(
		PostRescanTaskRepository taskRepo,
		PostModerationInputReader inputs,
		PostAiPort aiPort,
		FeatureSwitchService switches,
		ContentRescanApplyTx applyTx,
		Clock clock) {
		this.taskRepo = taskRepo;
		this.inputs = inputs;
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
				applyTx.applyResult(claimed, new ModerationResult(true, 0.0, null, null), false);
				continue;
			}

			PostModerationInput input = inputs.read(claimed.postId(), claimed.scanVersion()).orElse(null);
			if (input == null) {
				applyTx.applyResult(claimed, new ModerationResult(true, 0.0, null, null), false);
				continue;
			}
			ModerationResult result = attempt(input);
			applyTx.applyResult(claimed, result, true);
		}
	}

	private @Nullable ModerationResult attempt(PostModerationInput input) {
		try {
			return aiPort.moderatePost(input);
		} catch (RuntimeException ignored) {
			return null;
		}
	}
}
