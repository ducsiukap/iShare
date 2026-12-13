package vn.ishare.administration.dto.internal;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.WarningLevel;

/**
 * Result of warning someone. {@code issued == false} means the user is already at the ceiling and
 * nothing was written; the caller turns that into a ban request.
 */
public record WarnOutcome(boolean issued, long warningId, WarningLevel level, int count, @Nullable Instant probationEndsAt) {

	public static WarnOutcome issued(long warningId, WarningLevel level, int count, Instant probationEndsAt) {
		return new WarnOutcome(true, warningId, level, count, probationEndsAt);
	}

	public static WarnOutcome heavy() {
		return new WarnOutcome(false, 0, WarningLevel.HEAVY, 0, null);
	}
}
