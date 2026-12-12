package vn.ishare.chat.dto.response;

import org.jspecify.annotations.Nullable;

/** A reader shown under the newest message (FR-M16-07.06). */
public record ChatPerson(long userId, String displayName, @Nullable String avatarUrl) { }
