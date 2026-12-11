package vn.ishare.common.web.sse;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Transport handle. Only the registry changes lifecycle state; identity is per tab/connection. */
public final class SseConnection {
	private final UUID id;
	private final long userId;
	private final long sid;
	private final Instant initializationDeadline;
	private final ManagedSseEmitter emitter;
	final SseConnectionRegistry registry;
	final SseOutgoingQueue outgoing;
	final Runnable dispatchTask;
	volatile SseConnectionState state = SseConnectionState.PREPARING;
	boolean httpBound; // Guarded by the registry lock, including readiness and closure decisions.
	boolean initializationStarted;
	@Nullable Instant httpDeadline; // Guarded by the registry lock.

	SseConnection(UUID id, long userId, long sid, Instant openedAt, Instant deadline, long timeout,
		SseConnectionRegistry registry, SseDeliveryDispatcher dispatcher) {
		this.id = id;
		this.userId = userId;
		this.sid = sid;
		this.initializationDeadline = deadline;
		this.registry = registry;
		this.outgoing = new SseOutgoingQueue(openedAt);
		this.dispatchTask = () -> dispatcher.runOne(this);
		this.emitter = new ManagedSseEmitter(timeout, registry, this);
	}

	public UUID id() { return id; }
	public long userId() { return userId; }
	public long sid() { return sid; }
	public Instant initializationDeadline() { return initializationDeadline; }
	public SseConnectionState state() { return state; }
	public SseEmitter emitter() { return emitter; }
	ManagedSseEmitter managedEmitter() { return emitter; }
}
