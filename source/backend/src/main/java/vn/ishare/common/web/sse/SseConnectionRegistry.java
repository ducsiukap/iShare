package vn.ishare.common.web.sse;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import org.jspecify.annotations.Nullable;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import vn.ishare.common.config.properties.SseProperties;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;

/** One-instance transport admission. No socket operation is performed while holding the registry lock. */
public final class SseConnectionRegistry {
	private final SseProperties properties;
	private final Clock clock;
	private final SseDeliveryDispatcher dispatcher;
	private final SseMetrics metrics;
	private final ReentrantLock lock = new ReentrantLock();
	private final Condition empty = lock.newCondition();
	private volatile boolean accepting = true;
	private final Map<UUID, SseConnection> connections = new HashMap<>();
	private final Map<Long, Map<UUID, SseConnection>> byUser = new HashMap<>();
    private final Map<vn.ishare.common.security.SessionStreamAccess.Key,Map<UUID,SseConnection>> bySession=new HashMap<>();
    private vn.ishare.common.security.SessionStreamAccess sessionAccess=keys->java.util.Set.of();
    public void configureSessionAccess(vn.ishare.common.security.SessionStreamAccess access){this.sessionAccess=Objects.requireNonNull(access);}
    public boolean authorized(SseConnection connection){
        if(connection.sid()==0)return true; // Trusted core-only reservations; no authenticated endpoint uses this path.
        try{return sessionAccess.validSessions(java.util.Set.of(new vn.ishare.common.security.SessionStreamAccess.Key(connection.userId(),connection.sid()))).contains(new vn.ishare.common.security.SessionStreamAccess.Key(connection.userId(),connection.sid()));}
        catch(RuntimeException unavailable){return false;}
    }
    public List<SseConnection> authorized(List<SseConnection> candidates){
        var keys=candidates.stream().filter(c->c.sid()>0).map(c->new vn.ishare.common.security.SessionStreamAccess.Key(c.userId(),c.sid())).collect(java.util.stream.Collectors.toSet());
        java.util.Set<vn.ishare.common.security.SessionStreamAccess.Key> valid;
        try{valid=keys.isEmpty()?java.util.Set.of():sessionAccess.validSessions(keys);}catch(RuntimeException unavailable){valid=java.util.Set.of();}
        var admitted=new ArrayList<SseConnection>();
        for(var c:candidates){if(c.sid()==0||valid.contains(new vn.ishare.common.security.SessionStreamAccess.Key(c.userId(),c.sid())))admitted.add(c);else close(c);}
        return admitted;
    }
    public void closeSession(long userId,long sid){
        List<SseConnection> selected;lock.lock();
        try{var current=bySession.get(new vn.ishare.common.security.SessionStreamAccess.Key(userId,sid));selected=current==null?List.of():List.copyOf(current.values());}
        finally{lock.unlock();}
        selected.forEach(this::close);
    }

	public SseConnectionRegistry(SseProperties properties, Clock clock, SseDeliveryDispatcher dispatcher,
		SseMetrics metrics) {
		this.properties = Objects.requireNonNull(properties);
		this.clock = Objects.requireNonNull(clock);
		this.dispatcher = Objects.requireNonNull(dispatcher);
		this.metrics = Objects.requireNonNull(metrics);
	}

	public SseConnection open(long userId) { return open(userId,0); }
	public SseConnection open(long userId,long sid) {
        if(sid<0)throw new IllegalArgumentException("Invalid session identity");
		requireUserId(userId);
		expireConnections();
		lock.lock();
		try {
			if (!accepting || !dispatcher.accepting()) {
				throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE, "Dịch vụ SSE đang dừng");
			}
			Map<UUID, SseConnection> userConnections = byUser.get(userId);
			if (userConnections != null && userConnections.size() >= properties.maxConnectionsPerUser()) {
				throw new BusinessException(CommonErrorCode.RATE_LIMITED,
					"Đã đạt giới hạn kết nối SSE của tài khoản").with("retryAfterSeconds", 1L);
			}
			if (connections.size() >= properties.maxConnections()) {
				throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE,
					"Hệ thống đã đạt giới hạn kết nối SSE, vui lòng thử lại sau");
			}
			UUID id;
			do { id = UUID.randomUUID(); } while (connections.containsKey(id));
			Instant now = clock.instant();
			SseConnection connection = new SseConnection(id, userId, sid, now,
				now.plus(properties.initializationTimeout()),
				properties.connectionTimeout().toMillis(), this, dispatcher);
			connections.put(id, connection);
			byUser.computeIfAbsent(userId, ignored -> new LinkedHashMap<>()).put(id, connection);
            if(sid>0)bySession.computeIfAbsent(new vn.ishare.common.security.SessionStreamAccess.Key(userId,sid),ignored->new LinkedHashMap<>()).put(id,connection);
			return connection;
		} finally {
			lock.unlock();
		}
	}

	/** Reserve the emitter for exactly one HTTP request, before MVC handles its return value. */
	SseConnection bind(SseEmitter emitter) {
		if (!(emitter instanceof ManagedSseEmitter managed) || managed.connection().registry != this) {
			throw new IllegalArgumentException("SSE emitter không thuộc registry này");
		}
		SseConnection connection = managed.connection();
		lock.lock();
		try {
			if (!owns(connection) || connection.state != SseConnectionState.PREPARING
				|| expired(connection, clock.instant())) {
				// Queue overflow/expiry may close PREPARING before the controller binds it.
				throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE,
					"Kết nối SSE không còn khả dụng, vui lòng kết nối lại");
			}
			if (connection.httpBound) {
				throw new IllegalStateException("Kết nối SSE đã được gắn với một yêu cầu HTTP");
			}
			connection.httpBound = true;
			return connection;
		} finally {
			lock.unlock();
		}
	}

	void beginHttpInitialization(SseConnection connection) {
		lock.lock();
		try {
			if (!owns(connection) || !connection.httpBound) {
				throw new IllegalStateException("Phải gắn SSE với HTTP lifecycle trước khi trả emitter");
			}
			if (connection.initializationStarted) {
				throw new IllegalStateException("SSE emitter chỉ được sử dụng cho một HTTP response");
			}
			connection.initializationStarted = true;
			connection.httpDeadline = clock.instant().plus(properties.connectionTimeout());
		} finally {
			lock.unlock();
		}
	}

	/** Called only after MVC initialized its emitter handler; a late callback cannot reopen a connection. */
	boolean activate(SseConnection connection) {
        if(!authorized(connection)){close(connection);return false;}
		boolean timedOut;
		lock.lock();
		try {
			if (!owns(connection) || !connection.httpBound || !connection.initializationStarted
				|| connection.state != SseConnectionState.PREPARING) {
				return false;
			}
			Instant now = clock.instant();
			timedOut = expired(connection, now);
			if (!timedOut) {
				connection.outgoing.activated(now);
				connection.state = SseConnectionState.ACTIVE;
				connection.outgoing.offerInitialComment(connection, properties);
			}
		} finally {
			lock.unlock();
		}
		if (timedOut) close(connection);
		else dispatcher.dispatch(connection);
		return !timedOut;
	}

	/** Snapshot for subsequent bounded delivery; CLOSING transports still consume admission slots. */
	public List<SseConnection> connectionsFor(long userId) {
		requireUserId(userId);
		expireConnections();
		lock.lock();
		try {
			Map<UUID, SseConnection> userConnections = byUser.get(userId);
			return userConnections == null ? List.of() : userConnections.values().stream()
				.filter(connection -> connection.state == SseConnectionState.PREPARING
					|| connection.state == SseConnectionState.ACTIVE).toList();
		} finally {
			lock.unlock();
		}
	}

	public boolean isOnline(long userId) {
		return connectionsFor(userId).stream().anyMatch(connection -> connection.state() == SseConnectionState.ACTIVE);
	}

	/** Enqueue only; the business thread never writes to the socket or waits for an emitter write lock. */
	public void offer(SseConnection connection, EncodedSseFrame frame) {
		Objects.requireNonNull(frame);
		if (connection.registry != this) throw new IllegalArgumentException("Kết nối SSE không thuộc registry này");
		if (!accepting) {
			close(connection);
			return;
		}
		if (!dispatcher.accepting()) {
			dispatchRejected(connection);
			return;
		}
		SseOutgoingQueue.Offer result = connection.outgoing.offer(connection, frame, properties);
		if (result == SseOutgoingQueue.Offer.OVERFLOW) {
			metrics.queueOverflowed();
			close(connection);
		}
		else if (result == SseOutgoingQueue.Offer.ACCEPTED) dispatcher.dispatch(connection);
	}

	/** Includes closing connections for lifecycle cleanup, never a mutable view of registry indexes. */
	public List<SseConnection> snapshot() {
		lock.lock();
		try { return List.copyOf(connections.values()); }
		finally { lock.unlock(); }
	}

	public void close(SseConnection connection) { finish(connection, null); }

	public void closeWithError(SseConnection connection, Throwable error) {
		finish(connection, Objects.requireNonNull(error));
	}

	private void finish(SseConnection connection, @Nullable Throwable error) {
		finish(connection, error, false);
	}

	private void finish(SseConnection connection, @Nullable Throwable error, boolean expiredOnly) {
		boolean bound;
		lock.lock();
		try {
			if (!owns(connection) || connection.state == SseConnectionState.CLOSING) return;
			if (expiredOnly && !expired(connection, clock.instant())) return;
			connection.state = SseConnectionState.CLOSING;
			bound = connection.httpBound;
		} finally {
			lock.unlock();
		}
		if (!bound) {
			// No HTTP transport exists and future binding is prohibited by CLOSING/CLOSED.
			transportCompleted(connection);
			return;
		}
		connection.outgoing.requestClose(error);
		dispatcher.dispatch(connection);
	}

	/** Worker-only: Spring completion may wait for its internal write lock or flush the response. */
	void completeTransport(SseConnection connection, @Nullable Throwable error) {
		lock.lock();
		try {
			if (!owns(connection)) return;
		} finally {
			lock.unlock();
		}
		if (error == null) connection.managedEmitter().finishTransport();
		else connection.managedEmitter().failTransport(error);
	}

	void transportClosing(SseConnection connection) {
		lock.lock();
		try {
			if (owns(connection)) connection.state = SseConnectionState.CLOSING;
		} finally {
			lock.unlock();
		}
		connection.outgoing.discardPending();
	}

	/** Shutdown/rejection must never fall back to network I/O on the caller thread. */
	void dispatchRejected(SseConnection connection) {
		boolean unbound;
		lock.lock();
		try {
			if (!owns(connection)) return;
			connection.state = SseConnectionState.CLOSING;
			unbound = !connection.httpBound;
		} finally {
			lock.unlock();
		}
		connection.outgoing.discardPending();
		if (unbound) transportCompleted(connection);
	}

	/** Both emitter and HTTP completion may call this. Exact handle ownership makes release idempotent. */
	void transportCompleted(SseConnection connection) {
		lock.lock();
		try {
			if (!owns(connection)) return;
			connection.state = SseConnectionState.CLOSED;
			// Remove any queued token before freeing its slot; a replacement must not grow the worker queue.
			dispatcher.forget(connection);
			connections.remove(connection.id());
			Map<UUID, SseConnection> userConnections = byUser.get(connection.userId());
			userConnections.remove(connection.id());
			if (userConnections.isEmpty()) byUser.remove(connection.userId());
            if(connection.sid()>0){var key=new vn.ishare.common.security.SessionStreamAccess.Key(connection.userId(),connection.sid());var scoped=bySession.get(key);if(scoped!=null){scoped.remove(connection.id());if(scoped.isEmpty())bySession.remove(key);}}
			if (connections.isEmpty()) empty.signalAll();
		} finally {
			lock.unlock();
		}
	}

	/** Re-check under the lock so a PREPARING snapshot cannot close a newly activated connection. */
	public void expireConnections() {
		List<SseConnection> candidates = new ArrayList<>();
		lock.lock();
		try {
			Instant now = clock.instant();
			for (SseConnection connection : connections.values()) {
				if (expired(connection, now)) candidates.add(connection);
			}
		} finally {
			lock.unlock();
		}
		for (SseConnection connection : candidates) finish(connection, null, true);
	}

	/** Maintenance only enqueues work; neither the scheduler nor a registry lock writes to the socket. */
	void maintain(EncodedSseFrame heartbeat) {
		if (!accepting) return;
		expireConnections();
		Instant now = clock.instant();
		for (SseConnection connection : snapshot()) {
			if (!accepting) return;
			if (connection.outgoing.offerHeartbeat(connection, heartbeat, properties, now)) {
				dispatcher.dispatch(connection);
			}
		}
	}

	public int connectionCount(SseConnectionState state) {
		lock.lock();
		try {
			int count = 0;
			for (SseConnection connection : connections.values()) {
				if (connection.state == state) count++;
			}
			return count;
		} finally {
			lock.unlock();
		}
	}

	void stopAdmissionAndClose() {
		List<SseConnection> current;
		lock.lock();
		try {
			accepting = false;
			current = List.copyOf(connections.values());
		} finally {
			lock.unlock();
		}
		current.forEach(this::close);
	}

	boolean awaitEmpty(long timeoutNanos) throws InterruptedException {
		lock.lockInterruptibly();
		try {
			long remaining = timeoutNanos;
			while (!connections.isEmpty()) {
				if (remaining <= 0) return false;
				remaining = empty.awaitNanos(remaining);
			}
			return true;
		} finally {
			lock.unlock();
		}
	}

	/** Logical resource disposal after shutdown only; does not assert that blocked socket writes were aborted. */
	int detachAfterShutdown() {
		lock.lock();
		try {
			if (accepting) throw new IllegalStateException("Phải dừng nhận kết nối SSE trước khi giải phóng registry");
			int detached = connections.size();
			for (SseConnection connection : connections.values()) {
				connection.state = SseConnectionState.CLOSED;
				dispatcher.forget(connection);
			}
			connections.clear();
            bySession.clear();
			byUser.clear();
			empty.signalAll();
			return detached;
		} finally {
			lock.unlock();
		}
	}

	private boolean owns(SseConnection connection) { return connections.get(connection.id()) == connection; }
	private static boolean expired(SseConnection connection, Instant now) {
		if (connection.state == SseConnectionState.PREPARING) {
			return !now.isBefore(connection.initializationDeadline());
		}
		return connection.state == SseConnectionState.ACTIVE && connection.httpDeadline != null
			&& !now.isBefore(connection.httpDeadline);
	}
	private static void requireUserId(long userId) {
		if (userId <= 0) throw new IllegalArgumentException("ID người dùng phải là số dương");
	}
}
