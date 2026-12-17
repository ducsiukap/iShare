package vn.ishare.workflow.job;

import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("!test & (!integration-test | docker-jobs)")
public class PostScanScheduler {

	private final PostScanJob postScanJob;

	public PostScanScheduler(PostScanJob postScanJob) {
		this.postScanJob = postScanJob;
	}

	@Scheduled(fixedDelay = 5_000)
	public void tick() {
		postScanJob.runOnce();
	}
}
