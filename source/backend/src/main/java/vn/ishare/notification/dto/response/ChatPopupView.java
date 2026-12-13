package vn.ishare.notification.dto.response;

import org.jspecify.annotations.Nullable;

public record ChatPopupView(
	long conversationId,
	long messageId,
	String senderName,
	@Nullable String avatarUrl,
	String preview
) {}
