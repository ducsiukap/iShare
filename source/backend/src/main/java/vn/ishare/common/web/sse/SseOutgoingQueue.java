package vn.ishare.common.web.sse;

import java.time.Instant;
import java.util.ArrayDeque;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.config.properties.SseProperties;

/** One connection's queue monitor never encloses network I/O or a registry call. */
final class SseOutgoingQueue {
	enum Offer { ACCEPTED, CLOSED, OVERFLOW }
	record Work(@Nullable EncodedSseFrame frame, boolean closing, @Nullable Throwable error) {}
	private final ArrayDeque<EncodedSseFrame> pending = new ArrayDeque<>();
	private long pendingBytes;
	private int pendingEvents;
	private @Nullable EncodedSseFrame inFlight;
	private boolean scheduled;
	private boolean closeRequested;
	private boolean closeAttempted;
	private @Nullable Throwable closeError;
	private Instant lastSuccessfulWrite;

	SseOutgoingQueue(Instant openedAt) { lastSuccessfulWrite = openedAt; }

	synchronized void activated(Instant now) { lastSuccessfulWrite = now; }
	synchronized void wrote(Instant now) { lastSuccessfulWrite = now; }

	/** Flush headers through the bounded pipeline without waiting for the first periodic heartbeat. */
	synchronized void offerInitialComment(SseConnection connection, SseProperties properties) {
		// Existing business work will flush headers itself; never overflow a full pre-ready queue for a ping.
		if (pendingEvents == 0) offer(connection, EncodedSseFrame.heartbeat(), properties);
	}

	/** Coalesce idle heartbeats: never accumulate them behind business work or a blocked write. */
	synchronized boolean offerHeartbeat(SseConnection connection, EncodedSseFrame frame,
		SseProperties properties, Instant now) {
		if (connection.state() != SseConnectionState.ACTIVE || pendingEvents != 0
			|| now.isBefore(lastSuccessfulWrite.plus(properties.heartbeatInterval()))) return false;
		return offer(connection, frame, properties) == Offer.ACCEPTED;
	}

	synchronized Offer offer(SseConnection connection, EncodedSseFrame frame, SseProperties properties) {
		if (connection.state() != SseConnectionState.PREPARING && connection.state() != SseConnectionState.ACTIVE) {
			return Offer.CLOSED;
		}
		if (pendingEvents >= properties.maxPendingEventsPerConnection()
			|| frame.byteSize() > properties.maxPendingBytesPerConnection() - pendingBytes) return Offer.OVERFLOW;
		pending.addLast(frame);
		pendingEvents++;
		pendingBytes += frame.byteSize();
		return Offer.ACCEPTED;
	}

	synchronized boolean claimDispatch(SseConnection connection) {
		if (scheduled || connection.state() == SseConnectionState.CLOSED) return false;
		if (!(closeRequested && !closeAttempted)
			&& !(connection.state() == SseConnectionState.ACTIVE && !pending.isEmpty())) return false;
		scheduled = true;
		return true;
	}

	synchronized @Nullable Work take(SseConnection connection) {
		if (connection.state() == SseConnectionState.CLOSED) return null;
		if (closeRequested && !closeAttempted) {
			closeAttempted = true;
			Work work = new Work(null, true, closeError);
			closeError = null;
			return work;
		}
		if (connection.state() != SseConnectionState.ACTIVE) return null;
		inFlight = pending.pollFirst();
		return inFlight == null ? null : new Work(inFlight, false, null);
	}

	synchronized void finished(@Nullable Work work) {
		if (work != null && work.frame() != null && inFlight == work.frame()) {
			pendingBytes -= inFlight.byteSize();
			pendingEvents--;
			inFlight = null;
		}
		scheduled = false;
	}

	synchronized void requestClose(@Nullable Throwable error) {
		discardPending();
		closeRequested = true;
		closeError = error;
	}

	synchronized void discardPending() {
		pending.clear();
		// Keep charging the frame still owned by a writer until that write returns.
		pendingBytes = inFlight == null ? 0 : inFlight.byteSize();
		pendingEvents = inFlight == null ? 0 : 1;
	}
}
