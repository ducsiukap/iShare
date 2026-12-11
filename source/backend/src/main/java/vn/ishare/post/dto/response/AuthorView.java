package vn.ishare.post.dto.response;

import org.jspecify.annotations.Nullable;

public record AuthorView(
	@Nullable Long id,
	@Nullable String username,
	String displayName,
	@Nullable String avatarUrl,
	boolean anonymous
) {}
