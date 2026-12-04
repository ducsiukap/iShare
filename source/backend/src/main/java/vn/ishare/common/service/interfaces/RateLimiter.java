package vn.ishare.common.service.interfaces;

import vn.ishare.common.ratelimit.RateLimitRule;

/** Each (key, rule) pair has an independent budget within one backend instance. */
public interface RateLimiter {
	/** Records one accepted request, or throws a business 429 with retryAfterSeconds. */
	void check(String key, RateLimitRule rule);

	/** Records one request only when the sliding-window budget permits it. */
	boolean tryAcquire(String key, RateLimitRule rule);
}
