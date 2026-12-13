package vn.ishare.notification.spi;

import java.util.Optional;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;

/**
 * Port from notification (layer 7) to chat (layer 5) for unread conversation count,
 * member preference authorization, and chat popup delivery context.
 */
public interface NotificationChatPort {

	long unreadConversationCount(long userId);

	ConversationReference requireCurrentMemberForPreference(@Nullable CurrentUser actor, long conversationId);

	Optional<ChatDeliveryContext> popupContext(long messageId, long recipientId);

	record ConversationReference(long conversationId) {}

	record ChatDeliveryContext(
		long conversationId,
		long messageId,
		long recipientId,
		String senderName,
		String preview) {}
}
