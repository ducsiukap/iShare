package vn.ishare.workflow.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.request.SetUpvoteRequest;
import vn.ishare.post.dto.response.UpvoteView;
import vn.ishare.workflow.service.interfaces.UpvoteWorkflow;

@RestController
@RequestMapping("/api/v1")
public class UpvoteController {

	private final UpvoteWorkflow upvoteWorkflow;

	public UpvoteController(UpvoteWorkflow upvoteWorkflow) {
		this.upvoteWorkflow = upvoteWorkflow;
	}

	@PutMapping("/posts/{postId}/upvote")
	public ApiResponse<UpvoteView> upvotePost(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId,
		@Valid @RequestBody SetUpvoteRequest request) {
		return new ApiResponse<>(
			200,
			"Đã cập nhật upvote bài viết",
			upvoteWorkflow.setPostUpvote(actor, postId, request.active()));
	}

	@PutMapping("/comments/{commentId}/upvote")
	public ApiResponse<UpvoteView> upvoteComment(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long commentId,
		@Valid @RequestBody SetUpvoteRequest request) {
		return new ApiResponse<>(
			200,
			"Đã cập nhật upvote bình luận",
			upvoteWorkflow.setCommentUpvote(actor, commentId, request.active()));
	}
}
