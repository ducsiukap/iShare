package vn.ishare.chat.dto.internal;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.user.enums.AccountStatus;

/** A stored message with its sender, before identity masking and recall masking. */
public record MessageRow(
	long id,
	long conversationId,
	String content,
	Instant sentAt,
	boolean recalled,
	long senderId,
	@Nullable String senderUsername,
	@Nullable String senderDisplayName,
	@Nullable String senderAvatar,
	AccountStatus senderStatus) { }
