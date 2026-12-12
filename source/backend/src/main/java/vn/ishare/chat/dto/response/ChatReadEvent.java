package vn.ishare.chat.dto.response;

/** Payload of the {@code chat.read} SSE event. */
public record ChatReadEvent(long conversationId, long userId, long lastReadMessageId) { }
