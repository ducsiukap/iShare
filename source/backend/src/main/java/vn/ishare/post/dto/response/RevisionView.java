package vn.ishare.post.dto.response;

import java.time.Instant;

public record RevisionView(
	long id,
	String title,
	String content,
	Instant editedAt,
	AuthorView editor
) {}
