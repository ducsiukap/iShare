package vn.ishare.notification.service.impl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.notification.repository.NotificationEmailRepository;
import vn.ishare.notification.entity.NotificationEmail;
import vn.ishare.notification.enums.*;
import vn.ishare.notification.service.interfaces.EmailQueueService;
import vn.ishare.user.dto.internal.GoogleLinkedContext;
@Service
public class EmailQueueServiceImpl implements EmailQueueService {
 private final NotificationEmailRepository emails;
 public EmailQueueServiceImpl(NotificationEmailRepository emails){this.emails=emails;}
 @Override @Transactional(propagation=Propagation.MANDATORY) public void enqueueGoogleLinked(GoogleLinkedContext context){emails.saveAndFlush(new NotificationEmail(EmailEventType.GOOGLE_LINKED,context.occurredAt(),EmailStatus.PENDING,0,null,context.recipient()));}
 @Override @Transactional(propagation=Propagation.MANDATORY)
 public void enqueuePasswordChanged(vn.ishare.user.dto.internal.PasswordChangedContext context){emails.saveAndFlush(new NotificationEmail(EmailEventType.PASSWORD_CHANGED,context.occurredAt(),EmailStatus.PENDING,0,null,context.recipient()));}

 @Override @Transactional(propagation=Propagation.MANDATORY)
 public void enqueueDeletionWarning(vn.ishare.user.dto.internal.DeletionWarningContext context){var row=new NotificationEmail(EmailEventType.DELETION_WARNING,context.queuedAt(),EmailStatus.PENDING,0,null,context.recipient());row.bindLifecycleCycle(context.cycle());emails.saveAndFlush(row);}

}
