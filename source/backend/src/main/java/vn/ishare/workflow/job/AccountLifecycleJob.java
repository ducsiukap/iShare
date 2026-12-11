package vn.ishare.workflow.job;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
@Component @Profile("!test & !integration-test")
public class AccountLifecycleJob {
 private final AccountLifecycleRunner runner;
 public AccountLifecycleJob(AccountLifecycleRunner runner){this.runner=runner;}
 @Scheduled(cron="0 * * * * *",zone="UTC") public void tick(){
  var result=runner.tick();var logger=org.slf4j.LoggerFactory.getLogger(getClass());
  if(result.failed()>0 || result.purgeDeferred()>0 || result.storagePending()>0)logger.warn("Lifecycle tick: warningQueued={}, purged={}, storagePending={}, skipped={}, failed={}, purgeDeferred={}",result.warningQueued(),result.purged(),result.storagePending(),result.skipped(),result.failed(),result.purgeDeferred());
  else if(result.warningQueued()>0 || result.purged()>0)logger.info("Lifecycle tick: warningQueued={}, purged={}, skipped={}",result.warningQueued(),result.purged(),result.skipped());
 }
}
