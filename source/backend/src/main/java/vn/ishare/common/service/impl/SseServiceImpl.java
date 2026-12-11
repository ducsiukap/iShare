package vn.ishare.common.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import vn.ishare.common.dto.sse.SseMessage;
import vn.ishare.common.service.interfaces.SseService;
import vn.ishare.common.web.sse.EncodedSseFrame;
import vn.ishare.common.web.sse.SseConnection;
import vn.ishare.common.web.sse.SseConnectionRegistry;
import vn.ishare.common.web.sse.SseFrameEncoder;

/** Best-effort, one-instance SSE. Callers own authorization, DTO selection and transaction commit. */
@Service
public final class SseServiceImpl implements SseService {
	private final SseConnectionRegistry registry;
	private final SseFrameEncoder encoder;

	public SseServiceImpl(SseConnectionRegistry registry, SseFrameEncoder encoder) {
		this.registry = registry;
		this.encoder = encoder;
	}

	@Override public SseEmitter open(long userId) { return registry.open(userId).emitter(); }
	@Override public boolean isOnline(long userId) { return registry.isOnline(userId); }

	@Override public void send(long userId, SseMessage<?> message) {
		requireUserId(userId);
		EncodedSseFrame frame = encoder.encode(message);
		for (SseConnection connection : registry.authorized(registry.connectionsFor(userId))) registry.offer(connection, frame);
	}

	@Override public void sendToAll(Iterable<Long> userIds, SseMessage<?> message) {
		Objects.requireNonNull(userIds, "Danh sách người nhận SSE không được null");
		registry.expireConnections();
		List<SseConnection> candidates = registry.authorized(registry.snapshot());
		Set<Long> connectedUsers = new HashSet<>();
		for (SseConnection connection : candidates) connectedUsers.add(connection.userId());
		// Bound the deduplication set by registered users, not a potentially large offline recipient list.
		Set<Long> selected = new HashSet<>();
		for (Long userId : userIds) {
			if (userId == null) throw new IllegalArgumentException("ID người nhận SSE không được null");
			requireUserId(userId);
			if (connectedUsers.contains(userId)) selected.add(userId);
		}
		EncodedSseFrame frame = encoder.encode(message);
		for (SseConnection connection : candidates) {
			if (selected.contains(connection.userId())) registry.offer(connection, frame);
		}
	}

	@Override public void broadcast(SseMessage<?> message) {
		EncodedSseFrame frame = encoder.encode(message);
		registry.expireConnections();
		for (SseConnection connection : registry.authorized(registry.snapshot())) registry.offer(connection, frame);
	}

	private static void requireUserId(long userId) {
		if (userId <= 0) throw new IllegalArgumentException("ID người dùng phải là số dương");
	}
}
