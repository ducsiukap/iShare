package vn.ishare.chat.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /conversations/{id}/messages}. Emptiness and the 1,000-word limit are domain
 * rules answered with the same VALIDATION_FAILED shape by {@code Message.create}; the size cap only
 * protects memory before the words are counted.
 */
public record SendMessageRequest(
	@NotNull(message = "Tin nhắn không được để trống.")
	@Size(max = 50_000, message = "Tin nhắn dài hơn 1.000 từ. Bạn rút gọn rồi gửi lại.")
	String content) { }
