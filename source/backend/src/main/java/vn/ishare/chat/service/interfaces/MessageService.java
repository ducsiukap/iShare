package vn.ishare.chat.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.chat.dto.internal.ReadMarkResult;
import vn.ishare.chat.dto.internal.SendMessageResult;
import vn.ishare.chat.dto.response.MessageView;
import vn.ishare.common.dto.response.CursorPage;

public interface MessageService {

	/** FR-M16-04: 20 messages per page, newest first; a former member sees only what was sent before leaving. */
	CursorPage<MessageView> history(long viewerId, long conversationId, @Nullable String cursor);

	/** FR-M16-07: moves the viewer's read marker forward, never back. */
	ReadMarkResult markRead(long viewerId, long conversationId, long lastMessageId);

	/**
	 * FR-M16-05: stores the message and the sender's read marker in one transaction. This is the only
	 * transactional step of sending; the caller pushes realtime events after it returns.
	 */
	SendMessageResult send(long senderId, long conversationId, String content);
}
