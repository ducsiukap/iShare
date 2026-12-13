package vn.ishare.ai.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;
import vn.ishare.ai.service.interfaces.DelayClock;

@Component
public class SystemDelayClock implements DelayClock {

	private final Clock clock;

	public SystemDelayClock(Clock clock) {
		this.clock = clock;
	}

	@Override
	public void waitDelay(Duration duration) {
		if (duration.isZero() || duration.isNegative()) {
			return;
		}
		try {
			Thread.sleep(duration.toMillis());
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while waiting for AI retry backoff", ex);
		}
	}

	@Override
	public Instant now() {
		return clock.instant();
	}
}
