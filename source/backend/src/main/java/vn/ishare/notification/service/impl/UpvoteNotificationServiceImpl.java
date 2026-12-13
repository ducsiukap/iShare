package vn.ishare.notification.service.impl;

import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.notification.dto.DeliveryDecision;
import vn.ishare.notification.dto.UpvoteOutcome;
import vn.ishare.notification.entity.CountedUpvoter;
import vn.ishare.notification.entity.Notification;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.repository.CountedUpvoterRepository;
import vn.ishare.notification.repository.NotificationRepository;
import vn.ishare.notification.service.interfaces.UpvoteNotificationService;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.user.entity.User;

@Service
public class UpvoteNotificationServiceImpl implements UpvoteNotificationService {

	private static final long WINDOW_SECONDS = 300L;

	private final NotificationRepository notifications;
	private final CountedUpvoterRepository countedUpvoters;
	private final NotificationPolicy policy;

	public UpvoteNotificationServiceImpl(
		NotificationRepository notifications,
		CountedUpvoterRepository countedUpvoters,
		NotificationPolicy policy) {
		this.notifications = notifications;
		this.countedUpvoters = countedUpvoters;
		this.policy = policy;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public UpvoteOutcome recordUpvoteDelta(
		boolean isPost,
		@Nullable Post post,
		@Nullable Comment comment,
		User recipient,
		User giver,
		boolean added,
		Instant occurredAt) {
		Long recipientId = recipient.getId();
		Long giverId = giver.getId();
		if (!added || recipientId == null || giverId == null) {
			return new UpvoteOutcome(false, null, recipientId != null ? recipientId : 0L, 0L);
		}

		NotificationEventType eventType = isPost
			? NotificationEventType.POST_UPVOTED
			: NotificationEventType.COMMENT_UPVOTED;
		Long postId = post != null ? post.getId() : null;
		Long commentId = comment != null ? comment.getId() : null;

		if (policy.evaluate(eventType, recipient, giver, postId, commentId) != DeliveryDecision.ALLOW) {
			return new UpvoteOutcome(false, null, recipientId, 0L);
		}

		Instant windowStart = occurredAt.minusSeconds(WINDOW_SECONDS);
		Optional<Notification> active = isPost && postId != null
			? notifications.findActivePostUpvoteWindow(recipientId, postId, windowStart)
			: (!isPost && commentId != null
				? notifications.findActiveCommentUpvoteWindow(recipientId, commentId, windowStart)
				: Optional.empty());

		if (active.isPresent()) {
			Notification existing = active.get();
			if (existing.getId() != null
				&& countedUpvoters.existsByNotificationIdAndUpvoterId(existing.getId(), giverId)) {
				return new UpvoteOutcome(false, existing.getId(), recipientId, 0L);
			}
			existing.appendGroupedUpvote(giver, occurredAt);
			notifications.saveAndFlush(existing);
			countedUpvoters.saveAndFlush(CountedUpvoter.create(existing, giver));
			long unread = notifications.countUnread(recipientId);
			return new UpvoteOutcome(true, existing.getId(), recipientId, unread);
		}

		Notification created = notifications.saveAndFlush(Notification.create(
			eventType, false, occurredAt, occurredAt, null,
			recipient, giver, post, comment,
			null, null, null, null, null, null, null, null));
		countedUpvoters.saveAndFlush(CountedUpvoter.create(created, giver));
		long unread = notifications.countUnread(recipientId);
		return new UpvoteOutcome(true, created.getId(), recipientId, unread);
	}
}
