package vn.ishare.notification.service.impl;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.AuthenticatedStreamService;
import vn.ishare.notification.service.interfaces.StreamSessionRegistry;

@Service
public class StreamSessionAuthorizationAdapter implements StreamSessionRegistry {

	private final AuthenticatedStreamService streams;

	public StreamSessionAuthorizationAdapter(AuthenticatedStreamService streams) {
		this.streams = streams;
	}

	@Override
	public SseEmitter open(@Nullable CurrentUser actor) {
		return streams.open(actor);
	}

	@Override
	public void closeSession(long userId, long sid) {
		streams.closeSession(userId, sid);
	}
}
