package vn.ishare.post.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.post.dto.request.CreateDraftRequest;
import vn.ishare.post.dto.request.UpdatePostRequest;
import vn.ishare.post.dto.response.PostDetailView;
import vn.ishare.post.dto.response.PostDraftView;
import vn.ishare.post.service.interfaces.PostAuthoringService;
import vn.ishare.post.service.interfaces.PostQueryService;

@RestController
@RequestMapping(ApiPaths.V1 + "/posts")
public class PostController {

	private final PostAuthoringService authoringService;
	private final PostQueryService queryService;

	public PostController(PostAuthoringService authoringService, PostQueryService queryService) {
		this.authoringService = authoringService;
		this.queryService = queryService;
	}

	@GetMapping("/{postId}")
	public ResponseEntity<ApiResponse<PostDetailView>> getDetail(
		@PathVariable long postId,
		HttpServletRequest request) {
		Object state = request.getAttribute(CurrentUser.class.getName());
		CurrentUser viewer = state instanceof CurrentUser verified ? verified : null;
		PostDetailView view = queryService.getDetail(postId, viewer);
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Thành công", view));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<PostDraftView>> createDraft(
		@Parameter(hidden = true) CurrentUser actor,
		@Valid @RequestBody CreateDraftRequest request) {
		PostDraftView view = authoringService.createDraft(actor, request);
		return ApiResponse.of(HttpStatus.CREATED, "Đã tạo bản nháp bài viết", view);
	}

	@PutMapping("/{postId}")
	public ResponseEntity<ApiResponse<PostDraftView>> updatePost(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId,
		@Valid @RequestBody UpdatePostRequest request) {
		PostDraftView view = authoringService.update(actor, postId, request);
		return ApiResponse.of(HttpStatus.OK, "Đã cập nhật bài viết", view);
	}
}
