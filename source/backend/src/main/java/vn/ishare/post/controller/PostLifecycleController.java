package vn.ishare.post.controller;

import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.post.dto.response.PostLifecycleView;
import vn.ishare.post.service.interfaces.PostLifecycleService;

@RestController
@RequestMapping(ApiPaths.V1 + "/posts")
public class PostLifecycleController {

	private final PostLifecycleService lifecycleService;

	public PostLifecycleController(PostLifecycleService lifecycleService) {
		this.lifecycleService = lifecycleService;
	}

	@DeleteMapping("/{postId}")
	public ResponseEntity<ApiResponse<PostLifecycleView>> softDelete(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId) {
		PostLifecycleView view = lifecycleService.softDelete(actor, postId);
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Đã xóa bài viết", view));
	}

	@PostMapping("/{postId}/restore")
	public ResponseEntity<ApiResponse<PostLifecycleView>> restore(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId) {
		PostLifecycleView view = lifecycleService.restore(actor, postId);
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Đã khôi phục bài viết", view));
	}
}
