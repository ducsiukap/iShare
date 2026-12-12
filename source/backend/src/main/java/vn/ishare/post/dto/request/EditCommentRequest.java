package vn.ishare.post.dto.request;

import jakarta.validation.constraints.NotBlank;

public record EditCommentRequest(
	@NotBlank(message = "Nội dung bình luận không được trống") String content
) {}
