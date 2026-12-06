package vn.ishare.common.web.sse;

import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.context.SmartLifecycle;
import vn.ishare.common.config.properties.SseProperties;

/** One maintenance timer and bounded shutdown. All transport writes stay on delivery workers. */
public final class SseLifecycle implements SmartLifecycle, AutoCloseable {
	private static final System.Logger LOG = System.getLogger(SseLifecycle.class.getName());
	private final SseConnectionRegistry registry;
	private final SseDeliveryDispatcher dispatcher;
	private final SseProperties properties;
	private final EncodedSseFrame heartbeat = EncodedSseFrame.heartbeat();
	private final ScheduledThreadPoolExecutor scheduler;
	private volatile boolean running;
	private boolean closed;

	public SseLifecycle(SseConnectionRegistry registry, SseDeliveryDispatcher dispatcher, SseProperties properties) {
		this.registry = registry;
		this.dispatcher = dispatcher;
		this.properties = properties;
		scheduler = new ScheduledThreadPoolExecutor(1,
			Thread.ofPlatform().daemon().name("ishare-sse-maintenance-", 0).factory());
		scheduler.setRemoveOnCancelPolicy(true);
		scheduler.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
		scheduler.setContinueExistingPeriodicTasksAfterShutdownPolicy(false);
	}

	@Override public synchronized void start() {
		if (running) return;
		if (closed) throw new IllegalStateException("Không thể khởi động lại SSE lifecycle đã đóng");
		// Derived polling cadence, not another business job/configuration. Execution can lag under load.
		long periodMillis = Math.min(1000, Math.min(properties.initializationTimeout().toMillis(),
			properties.heartbeatInterval().toMillis()));
		running = true;
		scheduler.scheduleWithFixedDelay(this::maintain, periodMillis, periodMillis, TimeUnit.MILLISECONDS);
	}

	private void maintain() {
		if (!running) return;
		try {
			registry.maintain(heartbeat);
		} catch (RuntimeException failure) {
			// A failed pass must not silently cancel every future timer invocation. Never log payload/credentials.
			LOG.log(System.Logger.Level.ERROR, "Không thể hoàn tất lượt bảo trì kết nối SSE");
		}
	}

	@Override public boolean isRunning() { return running; }

	/** Boot's HTTP graceful shutdown uses a lower phase; close SSE while the server can still complete requests. */
	@Override public int getPhase() { return SmartLifecycle.DEFAULT_PHASE; }

	@Override public synchronized void stop() {
		if (closed) return;
		closed = true;
		running = false;
		// Monotonic elapsed time is appropriate for a resource wait, independent of changes to the wall clock.
		long started = System.nanoTime();
		long budget = TimeUnit.MILLISECONDS.toNanos(properties.shutdownGrace().toMillis());
		boolean interrupted = false;
		boolean workersTerminated = false;
		scheduler.shutdownNow();
		try {
			registry.stopAdmissionAndClose();
			registry.awaitEmpty(remaining(started, budget));
			workersTerminated = dispatcher.shutdownGracefully(remaining(started, budget));
			scheduler.awaitTermination(remaining(started, budget), TimeUnit.NANOSECONDS);
		} catch (InterruptedException failure) {
			interrupted = true;
		} finally {
			dispatcher.close();
			int detached = registry.detachAfterShutdown();
			if (detached > 0 || !workersTerminated) {
				LOG.log(System.Logger.Level.WARNING,
					"SSE đã ngừng chờ shutdown; số transport chưa xác nhận hoàn tất: " + detached
						+ ". Yêu cầu ngắt worker không bảo đảm hủy ngay thao tác ghi mạng.");
			}
			if (interrupted) Thread.currentThread().interrupt();
		}
	}

	private static long remaining(long started, long budget) {
		return Math.max(0, budget - (System.nanoTime() - started));
	}

	@Override public void close() { stop(); }
}
