package vn.ishare.notification.service.interfaces;

import org.jspecify.annotations.Nullable;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import vn.ishare.common.security.CurrentUser;

public interface StreamSessionRegistry {

	SseEmitter open(@Nullable CurrentUser actor);

	void closeSession(long userId, long sid);
}
