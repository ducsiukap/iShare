package vn.ishare.chat.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.chat.enums.ConversationMemberStatus;
import vn.ishare.chat.enums.ConversationType;
import vn.ishare.user.enums.AccountStatus;

/**
 * Header of an opened conversation. For a direct chat {@code partnerId}, {@code username} and
 * {@code avatarUrl} describe the other person; for a group {@code memberCount} counts ACTIVE members.
 */
public record ConversationDetailView(
	long id,
	ConversationType type,
	String name,
	@Nullable Long memberCount,
	ConversationMemberStatus memberStatus,
	@Nullable AccountStatus partnerStatus,
	boolean readOnly,
	@Nullable Instant leftAt,
	@Nullable Long partnerId,
	@Nullable String username,
	@Nullable String avatarUrl) { }
