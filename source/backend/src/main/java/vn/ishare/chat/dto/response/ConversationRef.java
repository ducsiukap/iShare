package vn.ishare.chat.dto.response;

/** Result of {@code POST /conversations/direct}: the id of the existing or the new 1-1 conversation. */
public record ConversationRef(long id) { }
