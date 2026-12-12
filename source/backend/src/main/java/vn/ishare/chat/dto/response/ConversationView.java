package vn.ishare.chat.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.chat.enums.ConversationType;

/**
 * One inbox row. {@code lastMessage} is null when the newest visible message is recalled (the screen
 * shows "Tin nhắn đã bị thu hồi") or when the group has no message yet. {@code lastMessageMine} lets the
 * screen prefix the snippet with "Bạn: ".
 */
public record ConversationView(
	long id,
	ConversationType type,
	String name,
	@Nullable String avatarUrl,
	@Nullable String lastMessage,
	boolean lastMessageRecalled,
	boolean lastMessageMine,
	@Nullable Instant lastMessageAt,
	boolean unread,
	boolean muted) { }
