package vn.ishare.discovery.dto.response;

import org.jspecify.annotations.Nullable;

public record MentionSuggestionView(
	long userId,
	String username,
	String displayName,
	@Nullable String avatarUrl
) {}
