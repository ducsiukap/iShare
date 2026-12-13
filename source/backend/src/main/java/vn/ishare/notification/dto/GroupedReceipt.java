package vn.ishare.notification.dto;

import org.jspecify.annotations.Nullable;

public record GroupedReceipt(
	long recipientId,
	@Nullable Long notificationId,
	boolean createdNew,
	boolean suppressed,
	long unreadCount
) {}
