package vn.ishare.workflow.job;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.ObjectProvider;
import vn.ishare.user.service.interfaces.UserLifecycleQueryService;
import vn.ishare.workflow.service.interfaces.*;
import vn.ishare.workflow.dto.response.JobOutcome;
@Service
public class AccountLifecycleRunner {
 public record TickResult(int warningQueued,int skipped,int failed,int purgeDeferred,int purged,int storagePending) {}
 private final UserLifecycleQueryService queries;private final AccountLifecycleWorkflow workflow;private final ObjectProvider<AccountPurgeHandler> purge;private final Clock clock;
 private final AtomicBoolean running=new AtomicBoolean();private long warningAfter,deletionAfter;
 public AccountLifecycleRunner(UserLifecycleQueryService queries,AccountLifecycleWorkflow workflow,ObjectProvider<AccountPurgeHandler> purge,Clock clock){this.queries=queries;this.workflow=workflow;this.purge=purge;this.clock=clock;}
 public TickResult tick(){
  if(!running.compareAndSet(false,true))return new TickResult(0,0,0,0,0,0);
  int queued=0,skipped=0,failed=0,deferred=0,purged=0,storagePending=0;
  try{
   var handler=purge.getIfAvailable();
   try{var page=queries.deletionCandidates(clock.instant(),deletionAfter,100);deletionAfter=page.nextId()==null?0:page.nextId();for(var row:page.items()){if(handler==null){deferred++;continue;}try{var outcome=handler.purge(row.userId(),row.deactivatedAt());if(outcome==JobOutcome.PURGED)purged++;else if(outcome==JobOutcome.COMMITTED_STORAGE_PENDING)storagePending++;else skipped++;}catch(RuntimeException failure){failed++;}}}catch(RuntimeException failure){failed++;}
   try{var page=queries.warningCandidates(clock.instant(),warningAfter,100);warningAfter=page.nextId()==null?0:page.nextId();for(var row:page.items())try{if(workflow.warn(row.userId(),row.deactivatedAt())==JobOutcome.WARNING_QUEUED)queued++;else skipped++;}catch(RuntimeException failure){failed++;}}catch(RuntimeException failure){failed++;}
   return new TickResult(queued,skipped,failed,deferred,purged,storagePending);
  }finally{running.set(false);}
 }
}
