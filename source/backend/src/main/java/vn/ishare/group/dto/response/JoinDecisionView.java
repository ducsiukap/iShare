package vn.ishare.group.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.enums.GroupJoinRequestStatus;

public record JoinDecisionView(
	long requestId,
	GroupJoinRequestStatus status,
	@Nullable Long membershipId,
	@Nullable Instant joinedAt
) {}
