package vn.ishare.ai.service.interfaces;

import java.time.Duration;
import java.time.Instant;

/** Abstraction for retry backoff wait and current time to keep AiCallExecutor deterministic in tests. */
public interface DelayClock {

	void waitDelay(Duration duration);

	Instant now();
}
