package vn.ishare.workflow.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.ishare.workflow.service.impl.PostPermanenceTx;

@Component
@Profile("!test & !integration-test")
public class ExpireDeletedPostJob {

	private static final Logger log = LoggerFactory.getLogger(ExpireDeletedPostJob.class);

	private final PostPermanenceTx permanenceTx;

	public ExpireDeletedPostJob(PostPermanenceTx permanenceTx) {
		this.permanenceTx = permanenceTx;
	}

	@Scheduled(fixedDelay = 60_000)
	public void tick() {
		int expired = permanenceTx.expireDuePostsTick();
		if (expired > 0) {
			log.info("Marked {} deleted posts permanent", expired);
		}
	}
}
