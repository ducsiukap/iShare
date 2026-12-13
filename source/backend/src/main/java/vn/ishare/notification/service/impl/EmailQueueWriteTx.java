package vn.ishare.notification.service.impl;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.notification.repository.NotificationEmailRepository;
import vn.ishare.notification.enums.EmailEventType;
import vn.ishare.notification.enums.EmailStatus;
@Service
public class EmailQueueWriteTx {
 public record Attempt(long id,int number,long recipientId,EmailEventType type,Instant occurredAt,Instant lifecycleCycle,String appealLink) {}
 private final NotificationEmailRepository emails;
 public EmailQueueWriteTx(NotificationEmailRepository emails){this.emails=emails;}
 @Transactional public Attempt claim(long id,Instant now){
  var row=emails.lock(id).orElse(null);
  if(row==null || !row.due(now)) return null;
  if(row.effectiveAttempts()>=4){row.finishAttempt(false,true);return null;}
  row.startAttempt(now);
  return new Attempt(id,row.getAttemptsStarted(),row.getRecipient().getId(),row.getEventType(),row.getQueuedAt(),row.getLifecycleCycle(),row.getAppealLink());
 }
 @Transactional public void finish(Attempt attempt,boolean sent,boolean permanent){
  var row=emails.lock(attempt.id()).orElse(null);
  if(row!=null && row.getStatus()==EmailStatus.PENDING && row.getAttemptsStarted()==attempt.number()) row.finishAttempt(sent,permanent);
 }
}
