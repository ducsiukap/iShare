package vn.ishare.notification.service.interfaces;

public interface NotificationChatDispatcher {

	void dispatchChatReceived(
		long recipientId,
		long conversationId,
		long senderId,
		String preview,
		long unreadConversations);

	void dispatchChatCountChanged(long recipientId, long unreadConversations);
}
