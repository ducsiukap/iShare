package vn.ishare.post.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.post.dto.request.SelfVisibilityRequest;
import vn.ishare.post.dto.response.PostVisibilityView;
import vn.ishare.post.service.interfaces.PostVisibilityService;

@RestController
@RequestMapping(ApiPaths.V1 + "/posts")
public class PostVisibilityController {

	private final PostVisibilityService visibilityService;

	public PostVisibilityController(PostVisibilityService visibilityService) {
		this.visibilityService = visibilityService;
	}

	@PutMapping("/{postId}/self-visibility")
	public ApiResponse<PostVisibilityView> setSelfVisibility(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId,
		@Valid @RequestBody SelfVisibilityRequest request) {
		return new ApiResponse<>(
			200,
			"Đã cập nhật trạng thái hiển thị bài viết",
			visibilityService.setHidden(actor, postId, request.hidden()));
	}
}
