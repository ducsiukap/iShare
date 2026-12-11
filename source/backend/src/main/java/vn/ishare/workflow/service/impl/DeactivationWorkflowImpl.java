package vn.ishare.workflow.service.impl;
import java.time.Duration;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.AuthenticatedStreamService;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.user.dto.response.DeactivatedView;
import vn.ishare.group.service.interfaces.GroupAccountLifecycleService;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.workflow.service.interfaces.DeactivationWorkflow;
@Service
public class DeactivationWorkflowImpl implements DeactivationWorkflow {
 private final AccountService accounts;private final GroupAccountLifecycleService groups;private final NotificationService notices;private final SessionService sessions;private final AuthenticatedStreamService streams;
 public DeactivationWorkflowImpl(AccountService accounts,GroupAccountLifecycleService groups,NotificationService notices,SessionService sessions,AuthenticatedStreamService streams){this.accounts=accounts;this.groups=groups;this.notices=notices;this.sessions=sessions;this.streams=streams;}
 @Transactional public DeactivatedView deactivate(CurrentUser actor){
  var context=accounts.deactivateSelf(actor);var plan=groups.onDeactivated(context.userId(),context.deactivatedAt());var receipts=notices.ownerTransferred(plan,context.deactivatedAt());var oldSids=sessions.revokeAll(context.userId());
  TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){public void afterCommit(){
   for(long sid:oldSids)try{streams.closeSession(context.userId(),sid);}catch(RuntimeException unavailable){org.slf4j.LoggerFactory.getLogger(DeactivationWorkflowImpl.class).warn("Deactivation stream closure unconfirmed");}
   for(var receipt:receipts)try{notices.pushOwnerTransferred(receipt);}catch(RuntimeException unavailable){org.slf4j.LoggerFactory.getLogger(DeactivationWorkflowImpl.class).warn("Succession push unconfirmed");}
  }});
  return new DeactivatedView("DEACTIVATED",context.deactivatedAt().plus(Duration.ofDays(14)));
 }
}
