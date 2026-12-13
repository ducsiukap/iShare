package vn.ishare.notification.service.impl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.notification.entity.CountedUpvoter;
import vn.ishare.notification.entity.Notification;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.repository.CountedUpvoterRepository;
import vn.ishare.notification.repository.NotificationRepository;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.notification.dto.GoogleLinkedNotice;
import vn.ishare.user.dto.internal.GoogleLinkedContext;
import vn.ishare.common.service.interfaces.SseService;
import vn.ishare.common.dto.sse.SseMessage;
@Service
public class NotificationServiceImpl implements NotificationService {
 @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager em;
 private final NotificationRepository notifications;private final CountedUpvoterRepository countedUpvoters;private final SseService sse;
 public NotificationServiceImpl(NotificationRepository notifications,CountedUpvoterRepository countedUpvoters,SseService sse){this.notifications=notifications;this.countedUpvoters=countedUpvoters;this.sse=sse;}
 @Override @Transactional(propagation=Propagation.MANDATORY) public GoogleLinkedNotice googleLinked(GoogleLinkedContext context){
  var row=notifications.saveAndFlush(new Notification(NotificationEventType.GOOGLE_LINKED,false,context.occurredAt(),context.occurredAt(),null,context.recipient(),null,null,null,null,null,null,null,null,null,null,null));
  return new GoogleLinkedNotice(context.recipient().getId(),row.getId(),context.occurredAt());
 }
 @Override public void pushGoogleLinked(GoogleLinkedNotice notice){sse.send(notice.recipientId(),new SseMessage<>("notification.created",null));}
 @Override @Transactional(propagation=Propagation.MANDATORY)
 public vn.ishare.notification.dto.PasswordChangedNotice passwordChanged(vn.ishare.user.dto.internal.PasswordChangedContext context){
  var row=notifications.saveAndFlush(new Notification(NotificationEventType.PASSWORD_CHANGED,false,context.occurredAt(),context.occurredAt(),null,context.recipient(),null,null,null,null,null,null,null,null,null,null,null));
  return new vn.ishare.notification.dto.PasswordChangedNotice(context.recipient().getId(),row.getId(),context.occurredAt());
 }
 @Override public void pushPasswordChanged(vn.ishare.notification.dto.PasswordChangedNotice notice){sse.send(notice.recipientId(),new SseMessage<>("notification.created",null));}

 @Override @Transactional(propagation=Propagation.MANDATORY)
 public java.util.List<vn.ishare.notification.dto.OwnerTransferredNotice> ownerTransferred(vn.ishare.group.dto.internal.SuccessionPlan plan,java.time.Instant now){
  var receipts=new java.util.ArrayList<vn.ishare.notification.dto.OwnerTransferredNotice>();
  for(var transfer:plan.transfers()){
   var row=notifications.saveAndFlush(new Notification(NotificationEventType.GROUP_OWNER_TRANSFERRED,false,now,now,null,transfer.recipient(),null,null,null,transfer.group(),null,null,null,null,null,null,null));
   receipts.add(new vn.ishare.notification.dto.OwnerTransferredNotice(transfer.recipient().getId(),row.getId()));
  }
  return java.util.List.copyOf(receipts);
 }
 @Override public void pushOwnerTransferred(vn.ishare.notification.dto.OwnerTransferredNotice notice){sse.send(notice.recipientId(),new SseMessage<>("notification.created",null));}

 @Override
 @Transactional(propagation = Propagation.MANDATORY)
 public java.util.List<vn.ishare.notification.dto.PollEndedNotice> pollEnded(
   vn.ishare.post.entity.Post post,
   java.util.List<vn.ishare.user.entity.User> recipients,
   java.time.Instant occurredAt) {
  if (recipients == null || recipients.isEmpty()) {
   return java.util.List.of();
  }
  var seen = new java.util.LinkedHashSet<Long>();
  var notices = new java.util.ArrayList<vn.ishare.notification.dto.PollEndedNotice>();
  long postId = post.getId() != null ? post.getId() : 0L;
  for (var recipient : recipients) {
   if (recipient == null || recipient.getId() == null || !seen.add(recipient.getId())) {
    continue;
   }
   var row = notifications.saveAndFlush(new Notification(
    NotificationEventType.POLL_ENDED, false, occurredAt, occurredAt,
    null, recipient, null, post, null, null, null, null, null, null, null, null, null));
   notices.add(new vn.ishare.notification.dto.PollEndedNotice(recipient.getId(), row.getId(), postId));
  }
  return java.util.List.copyOf(notices);
 }

 @Override
 public void pushPollEnded(java.util.List<vn.ishare.notification.dto.PollEndedNotice> notices) {
  if (notices == null || notices.isEmpty()) {
   return;
  }
  var ids = notices.stream().map(vn.ishare.notification.dto.PollEndedNotice::recipientId).toList();
  sse.sendToAll(ids, new SseMessage<>("notification.created", null));
 }

 @Override
 @Transactional(propagation = Propagation.MANDATORY)
 public vn.ishare.notification.dto.MentionNotice recordMention(
   vn.ishare.user.entity.User recipient,
   vn.ishare.user.entity.User actor,
   vn.ishare.post.entity.@org.jspecify.annotations.Nullable Post post,
   vn.ishare.post.entity.@org.jspecify.annotations.Nullable Comment comment,
   java.time.Instant occurredAt) {
  var row = notifications.saveAndFlush(new Notification(
   NotificationEventType.MENTION, false, occurredAt, occurredAt,
   null, recipient, actor, post, comment, null, null, null, null, null, null, null, null));
  return new vn.ishare.notification.dto.MentionNotice(recipient.getId(), row.getId());
 }

 @Override
 public void pushMentions(java.util.List<vn.ishare.notification.dto.MentionNotice> notices) {
  if (notices == null || notices.isEmpty()) {
   return;
  }
  var ids = notices.stream().map(vn.ishare.notification.dto.MentionNotice::recipientId).toList();
  sse.sendToAll(ids, new SseMessage<>("notification.created", null));
 }

 @Override
 @Transactional(propagation = Propagation.MANDATORY)
 public void moderationNotice(
   NotificationEventType type,
   long recipientId,
   @org.jspecify.annotations.Nullable Long warningId,
   @org.jspecify.annotations.Nullable Long banId,
   @org.jspecify.annotations.Nullable Long reportId,
   @org.jspecify.annotations.Nullable String appealLink,
   java.time.Instant occurredAt) {
  notifications.saveAndFlush(new Notification(
   type, false, occurredAt, occurredAt,
   appealLink, em.getReference(vn.ishare.user.entity.User.class, recipientId), null, null, null, null,
   reportId == null ? null : em.getReference(vn.ishare.administration.entity.Report.class, reportId),
   warningId == null ? null : em.getReference(vn.ishare.administration.entity.Warning.class, warningId),
   banId == null ? null : em.getReference(vn.ishare.administration.entity.Ban.class, banId),
   null, null, null, null));
 }

 @Override
 public void pushCreated(long recipientId) {
  sse.send(recipientId, new SseMessage<>("notification.created", null));
 }

 @Override
 @Transactional(propagation = Propagation.MANDATORY)
 public void postOutcome(
   NotificationEventType type,
   vn.ishare.user.entity.User recipient,
   vn.ishare.post.entity.Post post,
   java.time.Instant occurredAt) {
  notifications.saveAndFlush(new Notification(
   type, false, occurredAt, occurredAt,
   null, recipient, null, post, null, null, null, null, null, null, null, null, null));
 }

 @Override
 public void pushPostOutcome(long recipientId) {
  sse.send(recipientId, new SseMessage<>("notification.created", null));
 }

 @Override
 @Transactional(propagation = Propagation.MANDATORY)
 public java.util.Optional<Long> recordUpvoteDelta(
   boolean isPost,
   vn.ishare.post.entity.@org.jspecify.annotations.Nullable Post post,
   vn.ishare.post.entity.@org.jspecify.annotations.Nullable Comment comment,
   vn.ishare.user.entity.User recipient,
   vn.ishare.user.entity.User giver,
   boolean added,
   java.time.Instant occurredAt) {
  if (!added || recipient.getId() == null || giver.getId() == null
    || java.util.Objects.equals(recipient.getId(), giver.getId())) {
   return java.util.Optional.empty();
  }
  java.time.Instant windowStart = occurredAt.minusSeconds(300);
  java.util.Optional<Notification> active = isPost && post != null && post.getId() != null
    ? notifications.findActivePostUpvoteWindow(recipient.getId(), post.getId(), windowStart)
    : (!isPost && comment != null && comment.getId() != null
      ? notifications.findActiveCommentUpvoteWindow(recipient.getId(), comment.getId(), windowStart)
      : java.util.Optional.empty());

  if (active.isPresent()) {
   Notification existing = active.get();
   if (existing.getId() != null && countedUpvoters.existsByNotificationIdAndUpvoterId(existing.getId(), giver.getId())) {
    return java.util.Optional.empty();
   }
   existing.bumpUnread(occurredAt);
   notifications.saveAndFlush(existing);
   countedUpvoters.saveAndFlush(new CountedUpvoter(existing, giver));
   return java.util.Optional.of(recipient.getId());
  }

  NotificationEventType type = isPost ? NotificationEventType.POST_UPVOTED : NotificationEventType.COMMENT_UPVOTED;
  Notification created = notifications.saveAndFlush(new Notification(
   type, false, occurredAt, occurredAt,
   null, recipient, giver, post, comment, null, null, null, null, null, null, null, null));
  countedUpvoters.saveAndFlush(new CountedUpvoter(created, giver));
  return java.util.Optional.of(recipient.getId());
 }

 @Override
 public void pushUpvoteNotification(long recipientId) {
  sse.send(recipientId, new SseMessage<>("notification.created", null));
 }

 @Override
 public void pushChatNotification(long recipientId, vn.ishare.notification.dto.ChatNotificationEvent event) {
  sse.send(recipientId, new SseMessage<>("notification.chat", event));
 }

}
