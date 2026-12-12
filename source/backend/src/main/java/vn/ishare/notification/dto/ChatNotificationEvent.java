package vn.ishare.notification.dto;

/**
 * Payload of the {@code notification.chat} event. The icon badge always follows {@code unreadConversations};
 * the popup opens only when {@code muted} is false and the recipient is not already viewing the conversation.
 */
public record ChatNotificationEvent(long conversationId, long messageId, String senderName, String preview,
	long unreadConversations, boolean muted) { }
