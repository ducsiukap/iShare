package vn.ishare.workflow.job;

import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("!test & (!integration-test | docker-jobs)")
public class ContentRescanScheduler {

	private final ContentRescanJob rescanJob;

	public ContentRescanScheduler(ContentRescanJob rescanJob) {
		this.rescanJob = rescanJob;
	}

	@Scheduled(fixedDelay = 5_000)
	public void tick() {
		rescanJob.runOnce();
	}
}
