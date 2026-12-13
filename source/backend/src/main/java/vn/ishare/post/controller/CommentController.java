package vn.ishare.post.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.post.dto.request.CreateCommentRequest;
import vn.ishare.post.dto.request.EditCommentRequest;
import vn.ishare.post.dto.response.CommentThreadPage;
import vn.ishare.post.dto.response.CommentView;
import vn.ishare.post.service.interfaces.CommentService;

@RestController
@RequestMapping(ApiPaths.V1)
public class CommentController {

	private final CommentService commentService;

	public CommentController(CommentService commentService) {
		this.commentService = commentService;
	}

	@GetMapping("/posts/{postId}/comments")
	public ResponseEntity<ApiResponse<CommentThreadPage>> listThreads(
		@PathVariable long postId,
		@RequestParam(required = false) @Nullable String sort,
		@RequestParam(required = false) @Nullable String cursor,
		@RequestParam(required = false) @Nullable Integer limit,
		HttpServletRequest request) {
		Object state = request.getAttribute(CurrentUser.class.getName());
		CurrentUser viewer = state instanceof CurrentUser verified ? verified : null;
		CommentThreadPage page = commentService.listThreads(postId, viewer, sort, cursor, limit);
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Thành công", page));
	}

	@PostMapping("/posts/{postId}/comments")
	public ResponseEntity<ApiResponse<CommentView>> create(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId,
		@Valid @RequestBody CreateCommentRequest request) {
		CommentView view = commentService.create(actor, postId, request.content(), request.replyToCommentId());
		return ApiResponse.of(HttpStatus.CREATED, "Đã đăng bình luận", view);
	}

	@PatchMapping("/comments/{commentId}")
	public ResponseEntity<ApiResponse<CommentView>> edit(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long commentId,
		@Valid @RequestBody EditCommentRequest request) {
		CommentView view = commentService.edit(actor, commentId, request.content());
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Đã cập nhật bình luận", view));
	}

	@DeleteMapping("/comments/{commentId}")
	public ResponseEntity<ApiResponse<CommentView>> softDelete(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long commentId) {
		CommentView view = commentService.softDelete(actor, commentId);
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Đã xóa bình luận", view));
	}
}
