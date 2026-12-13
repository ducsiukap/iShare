package vn.ishare.notification.dto.response;

import java.util.List;
import org.jspecify.annotations.Nullable;

public record NotificationPageView(
	List<NotificationView> items,
	@Nullable String nextCursor,
	long unreadCount) {}
