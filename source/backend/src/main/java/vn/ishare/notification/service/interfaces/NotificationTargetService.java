package vn.ishare.notification.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.dto.response.NotificationTarget;

/** Read-only target URL resolver called after markRead commits. */
public interface NotificationTargetService {

	NotificationTarget resolve(@Nullable CurrentUser actor, long notificationId);
}
