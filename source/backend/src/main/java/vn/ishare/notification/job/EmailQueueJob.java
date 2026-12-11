package vn.ishare.notification.job;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import vn.ishare.notification.service.impl.EmailQueueWorker;
@org.springframework.scheduling.annotation.EnableScheduling
@Component @Profile("!test & !integration-test")
public class EmailQueueJob {
 private final EmailQueueWorker worker;
 public EmailQueueJob(EmailQueueWorker worker){this.worker=worker;}
 @Scheduled(fixedDelay=60000,initialDelay=60000) public void poll(){worker.processBatch();}
}
