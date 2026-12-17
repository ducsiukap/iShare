package vn.ishare.workflow.job;

import java.time.Clock;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.ishare.ai.service.interfaces.SummaryService;

@Component
@Profile("!test & (!integration-test | docker-jobs)")
public class SummaryCacheExpiryJob {

	private final SummaryService summaryService;
	private final Clock clock;

	public SummaryCacheExpiryJob(SummaryService summaryService, Clock clock) {
		this.summaryService = summaryService;
		this.clock = clock;
	}

	@Scheduled(fixedDelay = 300_000)
	public int evictExpired() {
		return summaryService.evictExpired(clock.instant());
	}
}
