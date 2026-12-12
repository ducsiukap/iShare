package vn.ishare.workflow.job;

import java.time.Clock;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.ai.repository.PostSummaryRepository;
import vn.ishare.workflow.service.impl.SummaryApplyTx;

@Component
@Profile("!test & !integration-test")
public class SummaryCacheExpiryJob {

	private final PostSummaryRepository summaryRepo;
	private final Clock clock;

	public SummaryCacheExpiryJob(PostSummaryRepository summaryRepo, Clock clock) {
		this.summaryRepo = summaryRepo;
		this.clock = clock;
	}

	@Scheduled(fixedDelay = 300_000)
	@Transactional
	public int evictExpired() {
		return summaryRepo.deleteExpired(clock.instant().minus(SummaryApplyTx.CACHE_TTL));
	}
}
