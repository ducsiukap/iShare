package vn.ishare.workflow.service.impl;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.user.service.interfaces.UserLifecycleService;
import vn.ishare.notification.service.interfaces.EmailQueueService;
import vn.ishare.workflow.service.interfaces.AccountLifecycleWorkflow;
import vn.ishare.workflow.dto.response.JobOutcome;
@Service
public class AccountLifecycleWorkflowImpl implements AccountLifecycleWorkflow {
 private final UserLifecycleService users;private final EmailQueueService emails;
 public AccountLifecycleWorkflowImpl(UserLifecycleService users,EmailQueueService emails){this.users=users;this.emails=emails;}
 @Transactional public JobOutcome warn(long id,Instant cycle){var context=users.prepareWarning(id,cycle);if(context.isEmpty())return JobOutcome.SKIPPED;emails.enqueueDeletionWarning(context.get());return JobOutcome.WARNING_QUEUED;}
}
