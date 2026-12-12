package vn.ishare.chat.service.impl;

import java.util.List;
import org.springframework.stereotype.Service;
import vn.ishare.chat.dto.response.ChatReadEvent;
import vn.ishare.chat.dto.response.MessageView;
import vn.ishare.chat.service.interfaces.ChatRealtime;
import vn.ishare.common.dto.sse.SseMessage;
import vn.ishare.common.service.interfaces.SseService;

@Service
public class ChatRealtimeImpl implements ChatRealtime {
	static final String MESSAGE_EVENT = "chat.message";
	static final String READ_EVENT = "chat.read";

	private final SseService sse;

	public ChatRealtimeImpl(SseService sse) {
		this.sse = sse;
	}

	@Override
	public void pushMessage(List<Long> recipientIds, MessageView message) {
		if (recipientIds.isEmpty()) return;
		sse.sendToAll(recipientIds, new SseMessage<>(MESSAGE_EVENT, message));
	}

	@Override
	public void pushRead(List<Long> recipientIds, ChatReadEvent event) {
		if (recipientIds.isEmpty()) return;
		sse.sendToAll(recipientIds, new SseMessage<>(READ_EVENT, event));
	}
}
