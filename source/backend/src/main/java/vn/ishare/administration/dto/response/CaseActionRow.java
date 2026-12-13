package vn.ishare.administration.dto.response;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import vn.ishare.user.enums.UserRole;

/** An entry of the case's own action log, so whoever picks the case up next sees what was done. */
public record CaseActionRow(
	String action,
	@Nullable Long actorId,
	@Nullable String actorName,
	@Nullable UserRole actorRole,
	@Nullable Long targetUserId,
	@Nullable String targetUserName,
	@Nullable String reason,
	Instant createdAt,
	@Nullable PersonRef actor,
	@Nullable PersonRef target) { }
