package vn.ishare.notification.dto.response;

import org.jspecify.annotations.Nullable;

public record PublicActorView(
	long userId,
	String displayName,
	@Nullable String avatarUrl,
	boolean deleted,
	boolean deactivated) {}
