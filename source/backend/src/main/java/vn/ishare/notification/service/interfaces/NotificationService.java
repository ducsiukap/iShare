package vn.ishare.notification.service.interfaces;
import vn.ishare.user.dto.internal.GoogleLinkedContext;
import vn.ishare.notification.dto.GoogleLinkedNotice;
public interface NotificationService {GoogleLinkedNotice googleLinked(GoogleLinkedContext context);void pushGoogleLinked(GoogleLinkedNotice notice); vn.ishare.notification.dto.PasswordChangedNotice passwordChanged(vn.ishare.user.dto.internal.PasswordChangedContext context);
 void pushPasswordChanged(vn.ishare.notification.dto.PasswordChangedNotice notice);

 java.util.List<vn.ishare.notification.dto.OwnerTransferredNotice> ownerTransferred(vn.ishare.group.dto.internal.SuccessionPlan plan,java.time.Instant now);
 void pushOwnerTransferred(vn.ishare.notification.dto.OwnerTransferredNotice notice);

 java.util.List<vn.ishare.notification.dto.PollEndedNotice> pollEnded(vn.ishare.post.entity.Post post, java.util.List<vn.ishare.user.entity.User> recipients, java.time.Instant occurredAt);
 void pushPollEnded(java.util.List<vn.ishare.notification.dto.PollEndedNotice> notices);

 vn.ishare.notification.dto.MentionNotice recordMention(
   vn.ishare.user.entity.User recipient,
   vn.ishare.user.entity.User actor,
   vn.ishare.post.entity.@org.jspecify.annotations.Nullable Post post,
   vn.ishare.post.entity.@org.jspecify.annotations.Nullable Comment comment,
   java.time.Instant occurredAt);
 void pushMentions(java.util.List<vn.ishare.notification.dto.MentionNotice> notices);

 void postOutcome(
   vn.ishare.notification.enums.NotificationEventType type,
   vn.ishare.user.entity.User recipient,
   vn.ishare.post.entity.Post post,
   java.time.Instant occurredAt);
 void pushPostOutcome(long recipientId);

 java.util.Optional<Long> recordUpvoteDelta(
   boolean isPost,
   vn.ishare.post.entity.@org.jspecify.annotations.Nullable Post post,
   vn.ishare.post.entity.@org.jspecify.annotations.Nullable Comment comment,
   vn.ishare.user.entity.User recipient,
   vn.ishare.user.entity.User giver,
   boolean added,
   java.time.Instant occurredAt);
 void pushUpvoteNotification(long recipientId);

 /**
  * Pushes the {@code notification.chat} SSE event (M16 send flow). It stores no notification row and queues
  * no email (BR-M16-21); call it only after the message transaction has committed.
  */
 void pushChatNotification(long recipientId, vn.ishare.notification.dto.ChatNotificationEvent event);
 /**
  * Stores a moderation notice for {@code recipient}: a warning, a ban or the outcome of a case. Joins the caller's
  * transaction; push with {@link #pushCreated(long)} after it commits.
  */
 void moderationNotice(
   vn.ishare.notification.enums.NotificationEventType type,
   long recipientId,
   @org.jspecify.annotations.Nullable Long warningId,
   @org.jspecify.annotations.Nullable Long banId,
   @org.jspecify.annotations.Nullable Long reportId,
   @org.jspecify.annotations.Nullable String appealLink,
   java.time.Instant occurredAt);
 /** The generic {@code notification.created} SSE event; best effort, never part of a transaction. */
 void pushCreated(long recipientId);

}
