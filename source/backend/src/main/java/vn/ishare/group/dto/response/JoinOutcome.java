package vn.ishare.group.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record JoinOutcome(
	String state,
	@Nullable Long requestId,
	@Nullable Long membershipId,
	@Nullable Instant joinedAt
) {}
