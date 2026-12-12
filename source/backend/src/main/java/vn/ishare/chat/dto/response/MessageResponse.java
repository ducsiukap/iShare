package vn.ishare.chat.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** HTTP body of {@code 201 Created} for a sent message; same shape as the {@code chat.message} event. */
public record MessageResponse(
	long id,
	long conversationId,
	long senderId,
	String senderDisplayName,
	@Nullable String senderAvatarUrl,
	String senderState,
	@Nullable String content,
	Instant sentAt,
	boolean recalled,
	@Nullable ReceiptView receipt) {

	public static MessageResponse from(MessageView view) {
		return new MessageResponse(view.id(), view.conversationId(), view.senderId(), view.senderDisplayName(),
			view.senderAvatarUrl(), view.senderState(), view.content(), view.sentAt(), view.recalled(), view.receipt());
	}
}
