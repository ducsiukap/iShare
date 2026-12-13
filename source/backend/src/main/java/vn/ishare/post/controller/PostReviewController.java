package vn.ishare.post.controller;

import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.post.dto.response.CommentReviewView;
import vn.ishare.post.dto.response.PostReviewView;
import vn.ishare.post.service.interfaces.PostReviewService;

@RestController
@RequestMapping(ApiPaths.V1)
public class PostReviewController {

	private final PostReviewService reviewService;

	public PostReviewController(PostReviewService reviewService) {
		this.reviewService = reviewService;
	}

	@GetMapping("/posts/{postId}/review")
	public ResponseEntity<ApiResponse<PostReviewView>> reviewPost(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId,
		@RequestParam String contextType,
		@RequestParam long contextId) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(new ApiResponse<>(
				200,
				"Lấy nội dung bài viết chỉ đọc thành công",
				reviewService.getPostReview(actor, postId, contextType, contextId)));
	}

	@GetMapping("/comments/{commentId}/review")
	public ResponseEntity<ApiResponse<CommentReviewView>> reviewComment(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long commentId,
		@RequestParam String contextType,
		@RequestParam long contextId) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(new ApiResponse<>(
				200,
				"Lấy nội dung bình luận chỉ đọc thành công",
				reviewService.getCommentReview(actor, commentId, contextType, contextId)));
	}
}
