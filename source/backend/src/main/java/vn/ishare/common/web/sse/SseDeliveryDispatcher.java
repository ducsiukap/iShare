package vn.ishare.common.web.sse;

import java.io.IOException;
import java.time.Clock;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import vn.ishare.common.config.properties.SseProperties;

/** Bounded worker pool: at most one scheduled token per connection and one frame per turn. */
public final class SseDeliveryDispatcher implements AutoCloseable {
	private static final System.Logger LOG = System.getLogger(SseDeliveryDispatcher.class.getName());
	private final ThreadPoolExecutor workers;
	private final Clock clock;
	private final SseMetrics metrics;

	public SseDeliveryDispatcher(SseProperties properties, Clock clock, SseMetrics metrics) {
		this.clock = clock;
		this.metrics = metrics;
		int concurrency = Math.min(properties.sendConcurrency(), properties.maxConnections());
		workers = new ThreadPoolExecutor(concurrency, concurrency, 0, TimeUnit.MILLISECONDS,
			new ArrayBlockingQueue<>(properties.maxConnections()),
			Thread.ofPlatform().daemon().name("ishare-sse-send-", 0).factory(),
			new ThreadPoolExecutor.AbortPolicy());
	}

	boolean accepting() { return !workers.isShutdown(); }
	public int activeWorkerCount() { return workers.getActiveCount(); }
	public int queuedConnectionCount() { return workers.getQueue().size(); }

	void dispatch(SseConnection connection) {
		boolean rejected = false;
		// Serialize enqueue with forget(): no stale queued token may survive admission-slot release.
		synchronized (connection.outgoing) {
			if (!connection.outgoing.claimDispatch(connection)) return;
			try {
				workers.execute(connection.dispatchTask);
			} catch (RejectedExecutionException failure) {
				connection.outgoing.finished(null);
				rejected = true;
			}
		}
		if (rejected) connection.registry.dispatchRejected(connection);
	}

	void forget(SseConnection connection) {
		synchronized (connection.outgoing) {
			if (workers.remove(connection.dispatchTask)) connection.outgoing.finished(null);
			connection.outgoing.discardPending();
		}
	}

	void runOne(SseConnection connection) {
		SseOutgoingQueue.Work work = null;
		try {
			work = connection.outgoing.take(connection);
			if (work == null) return;
			if (work.closing()) connection.registry.completeTransport(connection, work.error());
			else if (work.frame() != null) {
                if(!connection.registry.authorized(connection)){connection.registry.close(connection);return;}
				if (work.frame().writeTo(connection.managedEmitter())) connection.outgoing.wrote(clock.instant());
			}
		} catch (IOException failure) {
			if (work != null && work.frame() != null) metrics.sendFailed();
			// Spring/container own the error dispatch; do not completeWithError again after failed I/O.
			connection.registry.transportClosing(connection);
			LOG.log(System.Logger.Level.WARNING, "Lỗi ghi SSE, kết nối: " + connection.id());
		} catch (RuntimeException failure) {
			if (work != null && work.frame() != null) metrics.sendFailed();
			connection.registry.closeWithError(connection, new IllegalStateException("Không thể gửi sự kiện SSE"));
			LOG.log(System.Logger.Level.WARNING, "Không thể xử lý SSE, kết nối: " + connection.id());
		} finally {
			connection.outgoing.finished(work);
			// Rejoin the tail rather than drain a busy connection indefinitely.
			dispatch(connection);
		}
	}

	boolean shutdownGracefully(long timeoutNanos) throws InterruptedException {
		workers.shutdown();
		return workers.awaitTermination(Math.max(0, timeoutNanos), TimeUnit.NANOSECONDS);
	}

	/** Interrupt is best effort; a blocked socket write is not guaranteed to return immediately. */
	@Override public void close() { workers.shutdownNow(); }
}
