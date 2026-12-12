package vn.ishare.post.dto.request;

import jakarta.validation.constraints.NotBlank;
import org.jspecify.annotations.Nullable;

public record CreateCommentRequest(
	@NotBlank(message = "Nội dung bình luận không được trống") String content,
	@Nullable Long replyToCommentId
) {}
