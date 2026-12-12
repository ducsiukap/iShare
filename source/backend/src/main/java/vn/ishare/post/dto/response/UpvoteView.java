package vn.ishare.post.dto.response;

import java.time.Instant;

public record UpvoteView(
	String target,
	boolean active,
	long count,
	Instant effectiveAt
) {}
