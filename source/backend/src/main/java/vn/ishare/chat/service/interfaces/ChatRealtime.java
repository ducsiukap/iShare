package vn.ishare.chat.service.interfaces;

import java.util.List;
import vn.ishare.chat.dto.response.ChatReadEvent;
import vn.ishare.chat.dto.response.MessageView;

/** Pushes chat events over SSE. Call only after the business transaction has committed. */
public interface ChatRealtime {

	void pushMessage(List<Long> recipientIds, MessageView message);

	void pushRead(List<Long> recipientIds, ChatReadEvent event);
}
