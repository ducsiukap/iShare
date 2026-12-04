package vn.ishare.common.ratelimit;

import java.time.Duration;
import java.util.Objects;

/** Immutable sliding-window budget chosen by the calling module. */
public record RateLimitRule(int limit, Duration window) {
	public RateLimitRule {
		Objects.requireNonNull(window);
		if (limit <= 0 || window.isNegative() || window.isZero()) {
			throw new IllegalArgumentException("Rate limit and window must be positive");
		}
	}
}
