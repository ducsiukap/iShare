package vn.ishare.user.dto.response;

import org.jspecify.annotations.Nullable;

/** A user found while typing a name (display name or username). Only active, fully set-up accounts are suggested. */
public record UserSuggestion(long userId, String username, String displayName, @Nullable String avatarUrl) { }
