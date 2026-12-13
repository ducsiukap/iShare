package vn.ishare.workflow.job;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.ishare.post.service.impl.PostModerationServiceImpl;
import vn.ishare.post.service.interfaces.PostModerationService;

/** AUT-M11-003: releases expired 30-min group review holds every 1 min without GROUP_ENABLED gate. */
@Component
public class GroupHoldExpiryJob {

	private static final Logger LOG = LoggerFactory.getLogger(GroupHoldExpiryJob.class);
	private static final int BATCH_LIMIT = 50;

	private final PostModerationService postModerationService;
	private final Clock clock;

	public GroupHoldExpiryJob(PostModerationService postModerationService, Clock clock) {
		this.postModerationService = postModerationService;
		this.clock = clock;
	}

	@Scheduled(fixedDelay = 60_000)
	public void tick() {
		Instant now = clock.instant();
		Instant cutoff = now.minus(PostModerationServiceImpl.HOLD_LEASE_DURATION);
		List<Long> dueIds = postModerationService.findDueGroupHoldIds(cutoff, BATCH_LIMIT);
		for (long postId : dueIds) {
			try {
				postModerationService.expireGroupHold(postId, clock.instant());
			} catch (RuntimeException ex) {
				LOG.warn("Failed to expire group hold for postId={}", postId, ex);
			}
		}
	}
}
