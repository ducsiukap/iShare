package vn.ishare.workflow.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.ishare.chat.dto.internal.SendMessageResult;
import vn.ishare.chat.dto.response.ChatReadEvent;
import vn.ishare.chat.dto.response.MessageView;
import vn.ishare.chat.service.interfaces.ChatQueryService;
import vn.ishare.chat.service.interfaces.ChatRealtime;
import vn.ishare.chat.service.interfaces.MessageService;
import vn.ishare.notification.dto.ChatNotificationEvent;
import vn.ishare.notification.service.interfaces.MuteService;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.workflow.service.interfaces.ChatWorkflowService;

/**
 * Deliberately not {@code @Transactional}: {@link MessageService#send} commits its own transaction, and
 * only afterwards are events pushed, so a recipient who reloads always finds the stored message.
 */
@Service
public class ChatWorkflowServiceImpl implements ChatWorkflowService {
	private static final Logger LOG = LoggerFactory.getLogger(ChatWorkflowServiceImpl.class);
	static final int PREVIEW_LENGTH = 100;

	private final MessageService messageService;
	private final ChatRealtime chatRealtime;
	private final ChatQueryService chatQueryService;
	private final MuteService muteService;
	private final NotificationService notificationService;

	public ChatWorkflowServiceImpl(MessageService messageService, ChatRealtime chatRealtime,
		ChatQueryService chatQueryService, MuteService muteService, NotificationService notificationService) {
		this.messageService = messageService;
		this.chatRealtime = chatRealtime;
		this.chatQueryService = chatQueryService;
		this.muteService = muteService;
		this.notificationService = notificationService;
	}

	@Override
	public MessageView sendMessage(long senderId, long conversationId, String content) {
		SendMessageResult result = messageService.send(senderId, conversationId, content);
		deliverAfterCommit(result, senderId);
		return result.message();
	}

	/** Best effort: a failed push never turns the already committed send into an error (DEC-069). */
	void deliverAfterCommit(SendMessageResult result, long senderId) {
		MessageView message = result.message();
		try {
			chatRealtime.pushMessage(result.activeMemberIds(), message);
			chatRealtime.pushRead(result.activeMemberIds(),
				new ChatReadEvent(message.conversationId(), senderId, message.id()));
		} catch (RuntimeException failure) {
			LOG.warn("chat event push failed for message {}", message.id());
		}
		for (long recipientId : result.eligibleRecipientIds()) {
			try {
				boolean muted = muteService.isChatMuted(recipientId, message.conversationId());
				long unread = chatQueryService.unreadConversationCount(recipientId);
				notificationService.pushChatNotification(recipientId, new ChatNotificationEvent(
					message.conversationId(), message.id(), message.senderDisplayName(), preview(message.content()),
					unread, muted));
			} catch (RuntimeException failure) {
				LOG.warn("notification.chat push failed for message {}", message.id());
			}
		}
	}

	public static String preview(String content) {
		if (content == null) return "";
		String flat = content.strip().replaceAll("\\s+", " ");
		if (flat.codePointCount(0, flat.length()) <= PREVIEW_LENGTH) return flat;
		return flat.substring(0, flat.offsetByCodePoints(0, PREVIEW_LENGTH)) + "…";
	}
}
