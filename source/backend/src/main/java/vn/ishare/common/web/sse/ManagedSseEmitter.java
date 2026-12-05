package vn.ishare.common.web.sse;

import java.io.IOException;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Prevents callers from bypassing bounded delivery into Spring's unbounded early-send buffer. */
final class ManagedSseEmitter extends SseEmitter {
	private final SseConnectionRegistry registry;
	private final SseConnection connection;

	ManagedSseEmitter(long timeout, SseConnectionRegistry registry, SseConnection connection) {
		super(timeout);
		this.registry = registry;
		this.connection = connection;
		onTimeout(() -> registry.transportClosing(connection));
		onError(error -> registry.transportClosing(connection));
		onCompletion(() -> registry.transportCompleted(connection));
	}

	@Override
	protected void extendResponse(ServerHttpResponse response) {
		registry.beginHttpInitialization(connection);
		super.extendResponse(response);
	}

	@Override public void send(Object data) { throw directWrite(); }
	@Override public void send(Object data, MediaType mediaType) { throw directWrite(); }
	@Override public void send(Set<DataWithMediaType> items) { throw directWrite(); }
	@Override public void send(SseEventBuilder builder) { throw directWrite(); }
	@Override public void complete() { registry.close(connection); }
	@Override public void completeWithError(Throwable error) { registry.closeWithError(connection, error); }

	void finishTransport() { super.complete(); }
	void failTransport(Throwable error) { super.completeWithError(error); }
	SseConnection connection() { return connection; }

	boolean writeEncoded(byte[] bytes) throws IOException {
		if (connection.state() != SseConnectionState.ACTIVE) return false;
		// Bypass only the guarded public overloads, not MVC initialization. Bytes already include SSE framing.
		super.send(Set.of(new DataWithMediaType(bytes, MediaType.TEXT_EVENT_STREAM)));
		return true;
	}

	private static IllegalStateException directWrite() {
		return new IllegalStateException("Gửi SSE phải thông qua SseService");
	}
}
