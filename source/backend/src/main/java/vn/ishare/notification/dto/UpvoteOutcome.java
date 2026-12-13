package vn.ishare.notification.dto;

import org.jspecify.annotations.Nullable;

public record UpvoteOutcome(
	boolean delivered,
	@Nullable Long notificationId,
	long recipientId,
	long unreadCount
) {}
