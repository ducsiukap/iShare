package vn.ishare.workflow.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.ishare.workflow.service.interfaces.PollWorkflow;

@Component
@Profile("!test & (!integration-test | docker-jobs)")
public class PollCloseJob {

	private static final Logger log = LoggerFactory.getLogger(PollCloseJob.class);

	private final PollWorkflow pollWorkflow;

	public PollCloseJob(PollWorkflow pollWorkflow) {
		this.pollWorkflow = pollWorkflow;
	}

	@Scheduled(fixedDelay = 60_000)
	public void tick() {
		int closed = pollWorkflow.closeDuePollsTick();
		if (closed > 0) {
			log.info("Closed {} due polls", closed);
		}
	}
}
