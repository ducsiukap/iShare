package vn.ishare.notification.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.dto.response.ChatUnreadView;
import vn.ishare.notification.dto.response.NotificationPageView;
import vn.ishare.notification.dto.response.UnreadCountView;

/** Read-only query facade for bell popover, notification page, unread count, and chat badge. */
public interface NotificationQueryService {

	NotificationPageView list(@Nullable CurrentUser actor, String surface, @Nullable String cursor);

	UnreadCountView unread(@Nullable CurrentUser actor);

	ChatUnreadView chatUnread(@Nullable CurrentUser actor);
}
