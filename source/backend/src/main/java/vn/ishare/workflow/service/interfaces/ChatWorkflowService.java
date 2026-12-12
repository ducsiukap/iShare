package vn.ishare.workflow.service.interfaces;

import vn.ishare.chat.dto.response.MessageView;

public interface ChatWorkflowService {

	/** FR-M16-05: saves the message, then pushes realtime events and the chat notification after commit. */
	MessageView sendMessage(long senderId, long conversationId, String content);
}
