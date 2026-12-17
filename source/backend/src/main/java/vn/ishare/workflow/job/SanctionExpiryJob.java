package vn.ishare.workflow.job;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import vn.ishare.administration.service.interfaces.sanction.SanctionExpiryService;

/**
 * Applies the expiry of probations and temporary bans. Reads and new warnings already apply a lapsed
 * probation on their own, so a late run never changes what anyone sees or is allowed to do.
 */
@Component
@Profile("!test & (!integration-test | docker-jobs)")
public class SanctionExpiryJob {

	private static final Logger log = LoggerFactory.getLogger(SanctionExpiryJob.class);

	private final SanctionExpiryService expiry;
	private final Clock clock;

	public SanctionExpiryJob(SanctionExpiryService expiry, Clock clock) {
		this.expiry = expiry;
		this.clock = clock;
	}

	@Scheduled(fixedDelay = 60_000)
	public void tick() {
		var now = clock.instant();
		int bans = expiry.expireTemporaryBans(now);
		int probations = expiry.expireProbations(now);
		if (bans > 0 || probations > 0) log.info("Sanction expiry: {} bans ended, {} probations stepped down", bans, probations);
	}
}
