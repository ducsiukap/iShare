package vn.ishare.chat.dto.internal;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.chat.enums.ConversationMemberStatus;
import vn.ishare.chat.enums.ConversationType;
import vn.ishare.user.enums.AccountStatus;

/** Raw inbox row: the conversation, the newest message the viewer may see, and the other person of a 1-1. */
public record InboxRow(
	long conversationId,
	ConversationType type,
	@Nullable String name,
	ConversationMemberStatus memberStatus,
	@Nullable Long lastReadMessageId,
	@Nullable Long lastMessageId,
	@Nullable String lastMessageContent,
	@Nullable Instant lastMessageSentAt,
	@Nullable Boolean lastMessageRecalled,
	@Nullable Long lastMessageSenderId,
	@Nullable Long partnerId,
	@Nullable String partnerUsername,
	@Nullable String partnerDisplayName,
	@Nullable String partnerAvatar,
	@Nullable AccountStatus partnerStatus) { }
