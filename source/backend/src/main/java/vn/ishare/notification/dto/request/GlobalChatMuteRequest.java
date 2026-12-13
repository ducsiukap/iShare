package vn.ishare.notification.dto.request;

import jakarta.validation.constraints.NotNull;

public record GlobalChatMuteRequest(
	@NotNull(message = "Trạng thái tắt thông báo Chat không được trống")
	Boolean allChatMuted) {}
