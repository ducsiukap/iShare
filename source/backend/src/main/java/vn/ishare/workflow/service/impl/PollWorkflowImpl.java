package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.dto.PollEndedNotice;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.post.dto.response.PollView;
import vn.ishare.post.repository.PollRepository;
import vn.ishare.post.service.interfaces.PollService;
import vn.ishare.workflow.service.impl.PollWriteTx.TxResult;
import vn.ishare.workflow.service.interfaces.PollWorkflow;

@Service
public class PollWorkflowImpl implements PollWorkflow {

	private static final int BATCH_SIZE = 50;

	private final PollWriteTx writeTx;
	private final PollService pollService;
	private final PollRepository pollRepo;
	private final NotificationService notificationService;
	private final Clock clock;

	public PollWorkflowImpl(
		PollWriteTx writeTx,
		PollService pollService,
		PollRepository pollRepo,
		NotificationService notificationService,
		Clock clock) {
		this.writeTx = writeTx;
		this.pollService = pollService;
		this.pollRepo = pollRepo;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Override
	public PollView changeDeadline(CurrentUser actor, long postId, Instant expiresAt) {
		TxResult result = writeTx.changeDeadline(actor, postId, expiresAt);
		if (!result.notices().isEmpty()) {
			notificationService.pushPollEnded(result.notices());
		}
		return result.view();
	}

	@Override
	public PollView closeNow(CurrentUser actor, long postId) {
		TxResult result = writeTx.closeNow(actor, postId);
		if (!result.notices().isEmpty()) {
			notificationService.pushPollEnded(result.notices());
		}
		return result.view();
	}

	@Override
	public PollView appendOption(CurrentUser actor, long postId, String label) {
		return pollService.appendOption(actor, postId, label);
	}

	@Override
	public int closeDuePollsTick() {
		Instant now = clock.instant();
		long cursor = 0L;
		int closedCount = 0;
		while (true) {
			List<Long> duePostIds = pollRepo.findDuePostIds(now, cursor, PageRequest.of(0, BATCH_SIZE));
			if (duePostIds.isEmpty()) {
				break;
			}
			for (Long postId : duePostIds) {
				cursor = postId;
				List<PollEndedNotice> notices = writeTx.closeDuePoll(postId);
				if (!notices.isEmpty()) {
					closedCount++;
					notificationService.pushPollEnded(notices);
				}
			}
			if (duePostIds.size() < BATCH_SIZE) {
				break;
			}
		}
		return closedCount;
	}
}
