package vn.ishare.group.dto.response;

import java.time.Instant;

public record HolderView(
	long memberId,
	String displayName,
	Instant lastActionAt,
	Instant expiresAt
) {}
