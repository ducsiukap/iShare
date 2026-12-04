package vn.ishare.common.util.claim;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** Pure claim predicates. The owning module must acquire/update claims atomically in its DB. */
public final class ClaimRules {
	public static final Duration TIMEOUT = Duration.ofMinutes(30);
	private ClaimRules() { }

	/** Exactly thirty minutes of inactivity expires the claim; future activity does not. */
	public static boolean isExpired(Instant lastActionAt, Instant now) {
		Objects.requireNonNull(lastActionAt);
		Objects.requireNonNull(now);
		// Duration avoids overflowing Instant.MAX when adding TIMEOUT to a stored timestamp.
		return Duration.between(lastActionAt, now).compareTo(TIMEOUT) >= 0;
	}

	public static boolean isHeldByOther(Long holderId, Instant lastActionAt, long me, Instant now) {
		if (me <= 0 || (holderId != null && holderId <= 0)) {
			throw new IllegalArgumentException("Claim user IDs must be positive");
		}
		Objects.requireNonNull(now);
		if (holderId == null) return false;
		Objects.requireNonNull(lastActionAt);
		return holderId != me && !isExpired(lastActionAt, now);
	}
}
