package vn.ishare.ai.service.interfaces;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import vn.ishare.ai.dto.CallContext;
import vn.ishare.ai.dto.LogicalOutcome;
import vn.ishare.ai.dto.SummaryCacheView;
import vn.ishare.ai.dto.SummaryComputation;
import vn.ishare.ai.dto.SummarySnapshot;
import vn.ishare.post.entity.Post;

/**
 * Split-protocol summary cache & generation service:
 * lookup -> generate (outside tx) -> store (under caller Post lock).
 */
public interface SummaryService {

	Duration CACHE_TTL = Duration.ofHours(24);

	Optional<SummaryCacheView> lookup(long postId, long expectedTextVersion, Instant now);

	LogicalOutcome<SummaryComputation> generate(SummarySnapshot snapshot, CallContext context);

	SummaryCacheView store(Post postRef, SummaryComputation computation, Instant now);

	void invalidate(long postId);

	int evictExpired(Instant now);
}
