package vn.ishare.common.service.interfaces;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import vn.ishare.common.dto.sse.SseMessage;

/**
 * One-instance, best-effort delivery contract; business data remains authoritative in its owner DB.
 * Call after the required business transaction commits. SSE failure must not be reported as rollback
 * of an already committed write. This interface alone opens no endpoint and supplies no authentication.
 */
public interface SseService {
	/**
	 * Reserve a connection for a positive user ID supplied by a trusted server-side caller.
	 * The returned emitter starts PREPARING, not ready for writes or proof of an authenticated session.
	 * A later HTTP lifecycle bridge activates it only after MVC initialization, unless already closed.
	 * Global/per-user admission limits include PREPARING connections.
	 * Return the emitter to MVC only; callers must not bypass this service by writing directly to it.
	 * Per-user admission refusal uses business 429; exhausted global admission uses 503.
	 */
	SseEmitter open(long userId);

	/**
	 * Offer one encoded payload snapshot to each registered, nonclosed connection of this positive user ID.
	 * PREPARING connections retain bounded pending work until activation; offline users are a no-op.
	 * This is not a synchronous network-write or client-processing acknowledgement.
	 * Transport/overflow failure affects only the relevant connection; it must not block the business
	 * caller on socket I/O. Invalid IDs/arguments remain programmer errors, not offline-user failures.
	 * Serialization completes before enqueue; callers must not mutate DTOs during this call.
	 * Whole-frame size violations raise business 413 before any recipient is queued.
	 * Concurrent producers are ordered by each connection's enqueue operation, not a global event order.
	 */
	void send(long userId, SseMessage<?> message);

	/** As send(), for finite positive recipient IDs; duplicates must not cause duplicate fan-out. */
	void sendToAll(Iterable<Long> userIds, SseMessage<?> message);

	/** Deliver to current registered recipients only; no future replay is promised. */
	void broadcast(SseMessage<?> message);

	/** True only for a ready, nonclosed registered connection; not proof of human activity. */
	boolean isOnline(long userId);
}
