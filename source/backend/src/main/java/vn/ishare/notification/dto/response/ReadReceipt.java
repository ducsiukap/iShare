package vn.ishare.notification.dto.response;

public record ReadReceipt(long notificationId, boolean isRead, long unreadCount) {}
