package vn.ishare.workflow.job;

import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("!test & (!integration-test | docker-jobs)")
public class CommentScanScheduler {

	private final CommentScanJob commentScanJob;

	public CommentScanScheduler(CommentScanJob commentScanJob) {
		this.commentScanJob = commentScanJob;
	}

	@Scheduled(fixedDelay = 30_000)
	public void tick() {
		commentScanJob.runOnce();
	}
}
