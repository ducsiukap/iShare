package vn.ishare.workflow.job;

import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.ishare.workflow.service.interfaces.EmbeddingWorkflow;

@Component
@Profile("!test & (!integration-test | docker-jobs)")
public class EmbeddingJob {

	private final EmbeddingWorkflow workflow;

	public EmbeddingJob(EmbeddingWorkflow workflow) {
		this.workflow = workflow;
	}

	@Scheduled(fixedDelay = 60_000)
	public void runOnce() {
		workflow.runInitialCycle();
	}
}
