package vn.ishare.common.web.sse;

import java.util.concurrent.atomic.LongAdder;

/** Aggregate counters only: no user, connection, event-name or payload metric tags. */
public final class SseMetrics {
	private final LongAdder failedSends = new LongAdder();
	private final LongAdder queueOverflows = new LongAdder();

	void sendFailed() { failedSends.increment(); }
	void queueOverflowed() { queueOverflows.increment(); }
	public long failedSendCount() { return failedSends.sum(); }
	public long queueOverflowCount() { return queueOverflows.sum(); }
}
