package vn.ishare.workflow.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import vn.ishare.workflow.service.interfaces.AccountWorkflowService;
import vn.ishare.user.integration.google.*;
import vn.ishare.user.dto.request.GoogleSignupRequest;
import vn.ishare.user.dto.response.*;
import vn.ishare.user.service.interfaces.GoogleAccountService;
import vn.ishare.notification.service.interfaces.*;

@Service
public class AccountWorkflowServiceImpl implements AccountWorkflowService {
     private final vn.ishare.user.service.interfaces.UserPasswordService passwords;
     private final java.time.Clock clock;
     private final vn.ishare.user.service.interfaces.PasswordResetService resets;
     private final vn.ishare.user.service.interfaces.SessionService sessions;
     private final vn.ishare.user.service.interfaces.AuthMailService mail;
     private final vn.ishare.common.service.interfaces.AuthenticatedStreamService streams;
     private final GoogleAccountService accounts;
     private final GoogleContinuationStore continuations;
     private final NotificationService notices;
     private final EmailQueueService emails;

     public AccountWorkflowServiceImpl(GoogleAccountService accounts, GoogleContinuationStore continuations,
               NotificationService notices, EmailQueueService emails, vn.ishare.user.service.interfaces.UserPasswordService passwords, java.time.Clock clock, vn.ishare.user.service.interfaces.PasswordResetService resets, vn.ishare.user.service.interfaces.SessionService sessions, vn.ishare.user.service.interfaces.AuthMailService mail, vn.ishare.common.service.interfaces.AuthenticatedStreamService streams) {
          this.resets=resets;this.sessions=sessions;this.mail=mail;this.streams=streams;
          this.passwords=passwords; this.clock=clock;
          this.accounts = accounts;
          this.continuations = continuations;
          this.notices = notices;
          this.emails = emails;
     }

     @Override
     @Transactional
     public OAuthOutcome completeGoogle(GoogleIdentity identity, OAuthAttemptStore.Attempt attempt) {
          var result = accounts.linkAndAdmit(identity, attempt);
          if (result.isEmpty())
               return new OAuthOutcome.SignupRequired(attempt.requestId(),
                         continuations.issue(identity, attempt.clientChallenge()));
          var admitted = result.orElseThrow();
          if (admitted.linkedNow()) {
               var context = java.util.Objects.requireNonNull(admitted.notificationContext());
               var receipt = notices.googleLinked(context);
               emails.enqueueGoogleLinked(context);
               TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                         try {
                              notices.pushGoogleLinked(receipt);
                         } catch (RuntimeException failure) {
                              org.slf4j.LoggerFactory.getLogger(AccountWorkflowServiceImpl.class)
                                        .warn("Google-link push unconfirmed");
                         }
                    }
               });
          }
          return new OAuthOutcome.Authenticated(attempt.requestId(), admitted.auth());
     }

     @Override
     @Transactional
     public AuthView registerGoogle(GoogleContinuationStore.Lease lease, GoogleSignupRequest request) {
          TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
               @Override
               public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK)
                         continuations.release(lease);
                    else if (status == STATUS_COMMITTED)
                         continuations.consume(lease);
                    else
                         continuations.uncertain(lease);
               }
          });
          return accounts.register(lease, request);
     }
 @Override @Transactional
 public void changePassword(vn.ishare.common.security.CurrentUser actor,vn.ishare.user.dto.request.ChangePasswordRequest input){
  var context=passwords.changePassword(actor,input,clock.instant());
  var receipt=notices.passwordChanged(context);
  emails.enqueuePasswordChanged(context);
  TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
   @Override public void afterCommit(){try{notices.pushPasswordChanged(receipt);}catch(RuntimeException failure){org.slf4j.LoggerFactory.getLogger(AccountWorkflowServiceImpl.class).warn("Password-change push unconfirmed");}}
  });
 }

 @Override @Transactional(propagation=org.springframework.transaction.annotation.Propagation.NEVER)
 public ResetRequestView requestReset(String email){
  var prepared=resets.prepareReset(email);
  if(prepared instanceof vn.ishare.user.dto.internal.PreparedReset.NoSend no) return new ResetRequestView(no.next());
  var send=(vn.ishare.user.dto.internal.PreparedReset.Send)prepared;
  try{mail.sendReset(send.email(),send.rawToken());}catch(RuntimeException failure){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Password reset mail unconfirmed");}
  return new ResetRequestView(ResetRequestView.Next.CHECK_EMAIL);
 }
 @Override @Transactional
 public ResetView completeReset(vn.ishare.user.dto.request.ResetRequest input){
  var context=resets.reset(input);
  long userId=context.recipient().getId();
  var oldSids=sessions.revokeAll(userId);
  var auth=sessions.issueAndMap(context.recipient(),input.device(),context.occurredAt());
  var notice=notices.passwordChanged(context);emails.enqueuePasswordChanged(context);
  TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
   @Override public void afterCommit(){
    for(long sid:oldSids) try{streams.closeSession(userId,sid);}catch(RuntimeException failure){org.slf4j.LoggerFactory.getLogger(AccountWorkflowServiceImpl.class).warn("Reset stream cleanup unconfirmed");}
    try{notices.pushPasswordChanged(notice);}catch(RuntimeException failure){org.slf4j.LoggerFactory.getLogger(AccountWorkflowServiceImpl.class).warn("Reset push unconfirmed");}
   }
  });
  return new ResetView(auth);
 }

}
