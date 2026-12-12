package vn.ishare.workflow.service.impl;

import jakarta.persistence.EntityManager;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.dto.PollEndedNotice;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.post.dto.response.PollView;
import vn.ishare.post.service.interfaces.PollService;
import vn.ishare.post.service.interfaces.PollService.PollCloseResult;
import vn.ishare.post.service.interfaces.PollService.PollMutationResult;
import vn.ishare.user.entity.User;

@Component
public class PollWriteTx {

	private final PollService pollService;
	private final NotificationService notificationService;
	private final EntityManager em;

	public PollWriteTx(
		PollService pollService,
		NotificationService notificationService,
		EntityManager em) {
		this.pollService = pollService;
		this.notificationService = notificationService;
		this.em = em;
	}

	@Transactional
	public TxResult changeDeadline(CurrentUser actor, long postId, java.time.Instant expiresAt) {
		PollMutationResult res = pollService.changeDeadline(actor, postId, expiresAt);
		List<PollEndedNotice> notices = res.closedNow()
			? notificationService.pollEnded(res.post(), toUserRefs(res.recipientIds()), res.occurredAt())
			: List.of();
		return new TxResult(res.view(), notices);
	}

	@Transactional
	public TxResult closeNow(CurrentUser actor, long postId) {
		PollMutationResult res = pollService.closeNow(actor, postId);
		List<PollEndedNotice> notices = res.closedNow()
			? notificationService.pollEnded(res.post(), toUserRefs(res.recipientIds()), res.occurredAt())
			: List.of();
		return new TxResult(res.view(), notices);
	}

	@Transactional
	public List<PollEndedNotice> closeDuePoll(long postId) {
		PollCloseResult res = pollService.closeDuePoll(postId);
		if (res == null) {
			return List.of();
		}
		return notificationService.pollEnded(res.post(), toUserRefs(res.recipientIds()), res.occurredAt());
	}

	private List<User> toUserRefs(List<Long> ids) {
		return ids.stream().map(id -> em.getReference(User.class, id)).toList();
	}

	public record TxResult(PollView view, List<PollEndedNotice> notices) {}
}
