package vn.ishare.statistics.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.ishare.statistics.service.impl.AllTimeLeaderboardService;

@Component
@Profile("!test & (!integration-test | docker-jobs)")
public class AllTimeLeaderboardJob {

	private static final Logger LOG = LoggerFactory.getLogger(AllTimeLeaderboardJob.class);
	private final AllTimeLeaderboardService service;

	public AllTimeLeaderboardJob(AllTimeLeaderboardService service) {
		this.service = service;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void initialize() {
		try {
			refresh();
		} catch (RuntimeException failure) {
			LOG.error("Failed to initialize the all-time leaderboard", failure);
		}
	}

	@Scheduled(cron = "0 0 * * * *", zone = "Asia/Ho_Chi_Minh")
	public void refresh() {
		if (service.recompute()) {
			LOG.info("Refreshed the all-time leaderboard");
		}
	}
}
