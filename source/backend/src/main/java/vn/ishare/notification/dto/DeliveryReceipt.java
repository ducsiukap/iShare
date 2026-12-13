package vn.ishare.notification.dto;

import org.jspecify.annotations.Nullable;

public record DeliveryReceipt(
	long recipientId,
	@Nullable Long notificationId,
	DeliveryDecision decision,
	long unreadCount
) {
	public boolean delivered() {
		return decision == DeliveryDecision.ALLOW && notificationId != null;
	}
}
