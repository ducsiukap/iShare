package vn.ishare.common.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Service;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.ratelimit.RateLimitRule;
import vn.ishare.common.service.interfaces.RateLimiter;

/** Exact sliding log for one instance; cleanup runs on activity, never on a background job. */
@Service
public class InMemoryRateLimiter implements RateLimiter {
	private static final Duration SWEEP_INTERVAL = Duration.ofMinutes(1);
	private final Clock clock;
	private final ConcurrentHashMap<BucketKey, Bucket> buckets = new ConcurrentHashMap<>();
	private final AtomicReference<Instant> lastSweep;

	public InMemoryRateLimiter(Clock clock) {
		this.clock = Objects.requireNonNull(clock);
		this.lastSweep = new AtomicReference<>(clock.instant());
	}

	@Override public void check(String key, RateLimitRule rule) {
		long retryAfterSeconds = acquire(key, rule);
		if (retryAfterSeconds > 0) {
			throw new BusinessException(CommonErrorCode.RATE_LIMITED).with("retryAfterSeconds", retryAfterSeconds);
		}
	}

	@Override public boolean tryAcquire(String key, RateLimitRule rule) {
		return acquire(key, rule) == 0;
	}

	private long acquire(String key, RateLimitRule rule) {
		Objects.requireNonNull(key);
		Objects.requireNonNull(rule);
		if (key.isBlank()) throw new IllegalArgumentException("Rate limit key must not be blank");
		Instant observedNow = clock.instant();
		sweepIfDue(observedNow);
		long[] retry = {0};
		// Both acquisition and sweep removal use compute, so no writer can append to a detached bucket.
		buckets.compute(new BucketKey(key, rule), (bucketKey, existing) -> {
			Instant decisionTime = clock.instant();
			Bucket bucket = existing == null ? new Bucket(decisionTime) : existing;
			Instant now = bucket.advanceAndPrune(decisionTime, rule.window());
			if (bucket.accepted.size() < rule.limit()) {
				bucket.accepted.addLast(now);
			} else {
				Duration remaining = rule.window().minus(Duration.between(bucket.accepted.getFirst(), now));
				long seconds = remaining.getSeconds();
				retry[0] = remaining.getNano() == 0 || seconds == Long.MAX_VALUE ? seconds : seconds + 1;
			}
			return bucket;
		});
		return retry[0];
	}

	private void sweepIfDue(Instant now) {
		Instant previous = lastSweep.get();
		if (Duration.between(previous, now).compareTo(SWEEP_INTERVAL) < 0
			|| !lastSweep.compareAndSet(previous, now)) return;
		buckets.forEach((key, ignored) -> buckets.computeIfPresent(key, (bucketKey, bucket) -> {
			bucket.advanceAndPrune(now, key.rule().window());
			return bucket.accepted.isEmpty() ? null : bucket;
		}));
	}

	private record BucketKey(String key, RateLimitRule rule) { }

	/** Mutable state is accessed exclusively inside this key's map computation. */
	private static final class Bucket {
		private final ArrayDeque<Instant> accepted = new ArrayDeque<>();
		private Instant lastObserved;
		private Bucket(Instant now) { lastObserved = now; }

		private Instant advanceAndPrune(Instant observedNow, Duration window) {
			// Clock regression or a delayed thread must not reorder the sliding log or grant extra slots.
			if (observedNow.isAfter(lastObserved)) lastObserved = observedNow;
			while (!accepted.isEmpty()
				&& Duration.between(accepted.getFirst(), lastObserved).compareTo(window) >= 0) {
				accepted.removeFirst();
			}
			return lastObserved;
		}
	}
}
