package vn.ishare.notification.service.impl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.notification.entity.Notification;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.repository.NotificationRepository;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.notification.dto.GoogleLinkedNotice;
import vn.ishare.user.dto.internal.GoogleLinkedContext;
import vn.ishare.common.service.interfaces.SseService;
import vn.ishare.common.dto.sse.SseMessage;
@Service
public class NotificationServiceImpl implements NotificationService {
 private final NotificationRepository notifications;private final SseService sse;
 public NotificationServiceImpl(NotificationRepository notifications,SseService sse){this.notifications=notifications;this.sse=sse;}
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

}
