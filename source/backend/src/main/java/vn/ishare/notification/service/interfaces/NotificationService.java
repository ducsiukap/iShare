package vn.ishare.notification.service.interfaces;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.internal.SuccessionPlan;
import vn.ishare.notification.dto.ChatNotificationEvent;
import vn.ishare.notification.dto.DeliveryBatch;
import vn.ishare.notification.dto.DeliveryReceipt;
import vn.ishare.notification.dto.GoogleLinkedNotice;
import vn.ishare.notification.dto.MentionNotice;
import vn.ishare.notification.dto.NotificationDeliveryCommand;
import vn.ishare.notification.dto.OwnerTransferredNotice;
import vn.ishare.notification.dto.PasswordChangedNotice;
import vn.ishare.notification.dto.PollEndedNotice;
import vn.ishare.notification.dto.response.ReadAllReceipt;
import vn.ishare.notification.dto.response.ReadReceipt;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.user.dto.internal.GoogleLinkedContext;
import vn.ishare.user.dto.internal.PasswordChangedContext;
import vn.ishare.user.entity.User;

public interface NotificationService {

	DeliveryReceipt create(NotificationDeliveryCommand command);

	DeliveryBatch createBatch(List<NotificationDeliveryCommand> commands);

	DeliveryReceipt onFirstFollow(User follower, User followed, Instant occurredAt);

	DeliveryReceipt onFirstPublicPost(User author, User follower, Post post, Instant occurredAt);

	/**
	 * Pushes the {@code notification.chat} SSE event (M16 send flow). It stores no notification row and queues
	 * no email (BR-M16-21); call it only after the message transaction has committed.
	 */
	void pushChatNotification(long recipientId, ChatNotificationEvent event);

	/**
	 * Stores a moderation notice for {@code recipient}: a warning, a ban or the outcome of a case. Joins the caller's
	 * transaction; push with {@link #pushCreated(long)} after it commits.
	 */
	void moderationNotice(
		NotificationEventType type,
		long recipientId,
		@Nullable Long warningId,
		@Nullable Long banId,
		@Nullable Long reportId,
		@Nullable String appealLink,
		Instant occurredAt);

	/** The generic {@code notification.created} SSE event; best effort, never part of a transaction. */
	void pushCreated(long recipientId);

	GoogleLinkedNotice googleLinked(GoogleLinkedContext context);

	void pushGoogleLinked(GoogleLinkedNotice notice);

	PasswordChangedNotice passwordChanged(PasswordChangedContext context);

	void pushPasswordChanged(PasswordChangedNotice notice);

	List<OwnerTransferredNotice> ownerTransferred(SuccessionPlan plan, Instant now);

	void pushOwnerTransferred(OwnerTransferredNotice notice);

	List<PollEndedNotice> pollEnded(Post post, List<User> recipients, Instant occurredAt);

	void pushPollEnded(List<PollEndedNotice> notices);

	MentionNotice recordMention(
		User recipient,
		User actor,
		@Nullable Post post,
		@Nullable Comment comment,
		Instant occurredAt);

	void pushMentions(List<MentionNotice> notices);

	void postOutcome(
		NotificationEventType type,
		User recipient,
		Post post,
		Instant occurredAt);

	void pushPostOutcome(long recipientId);

	Optional<Long> recordUpvoteDelta(
		boolean isPost,
		@Nullable Post post,
		@Nullable Comment comment,
		User recipient,
		User giver,
		boolean added,
		Instant occurredAt);

	void pushUpvoteNotification(long recipientId);

	ReadReceipt markRead(@Nullable CurrentUser actor, long notificationId);

	ReadAllReceipt markAllRead(@Nullable CurrentUser actor);
}
