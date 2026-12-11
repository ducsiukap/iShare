package vn.ishare.workflow.service.impl;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.workflow.service.interfaces.AccountPurgeHandler;
import vn.ishare.workflow.dto.response.JobOutcome;
import vn.ishare.user.service.interfaces.UserAssetCleanupService;
import vn.ishare.common.service.interfaces.AuthenticatedStreamService;
import vn.ishare.notification.service.interfaces.NotificationService;
@Service @Transactional(propagation=Propagation.NEVER)
public class AccountPurgeHandlerImpl implements AccountPurgeHandler {
 private final AccountPurgeWriteTx writes;private final UserAssetCleanupService assets;private final AuthenticatedStreamService streams;private final NotificationService notices;
 public AccountPurgeHandlerImpl(AccountPurgeWriteTx writes,UserAssetCleanupService assets,AuthenticatedStreamService streams,NotificationService notices){this.writes=writes;this.assets=assets;this.streams=streams;this.notices=notices;}
 public JobOutcome purge(long id,Instant cycle){var committed=writes.purge(id,cycle);if(committed==null)return JobOutcome.SKIPPED;
  for(long sid:committed.oldSids())try{streams.closeSession(id,sid);}catch(RuntimeException failure){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Purge stream closure unconfirmed");}
  for(var receipt:committed.notices())try{notices.pushOwnerTransferred(receipt);}catch(RuntimeException failure){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Purge successor push unconfirmed");}
  try{return assets.deleteAfterCommit(committed.planId())==UserAssetCleanupService.CleanupOutcome.DONE?JobOutcome.PURGED:JobOutcome.COMMITTED_STORAGE_PENDING;}catch(RuntimeException failure){return JobOutcome.COMMITTED_STORAGE_PENDING;}
 }
}
