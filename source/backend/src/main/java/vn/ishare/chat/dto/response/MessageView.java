package vn.ishare.chat.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** One message as the viewer may see it. {@code senderState} is active, deactivated or deleted. */
public record MessageView(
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

	public MessageView withReceipt(@Nullable ReceiptView value) {
		return new MessageView(id, conversationId, senderId, senderDisplayName, senderAvatarUrl, senderState,
			content, sentAt, recalled, value);
	}
}
