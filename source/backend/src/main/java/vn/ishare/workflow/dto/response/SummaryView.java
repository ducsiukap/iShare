package vn.ishare.workflow.dto.response;

import java.time.Instant;

public record SummaryView(
	long postId,
	String summary,
	Instant createdAt,
	Instant expiresAt,
	long textVersion,
	String disclaimer
) {}
