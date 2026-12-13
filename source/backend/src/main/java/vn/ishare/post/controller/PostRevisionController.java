package vn.ishare.post.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.post.dto.response.RevisionPage;
import vn.ishare.post.service.interfaces.PostRevisionQueryService;

@RestController
@RequestMapping(ApiPaths.V1 + "/posts")
public class PostRevisionController {

	private final PostRevisionQueryService revisionQueryService;

	public PostRevisionController(PostRevisionQueryService revisionQueryService) {
		this.revisionQueryService = revisionQueryService;
	}

	@GetMapping("/{postId}/revisions")
	public ResponseEntity<ApiResponse<RevisionPage>> listRevisions(
		@PathVariable long postId,
		@RequestParam(required = false) @Nullable String cursor,
		@RequestParam(required = false) @Nullable Integer limit,
		HttpServletRequest request) {
		Object state = request.getAttribute(CurrentUser.class.getName());
		CurrentUser viewer = state instanceof CurrentUser verified ? verified : null;
		RevisionPage page = revisionQueryService.listRevisions(postId, viewer, cursor, limit);
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Thành công", page));
	}
}
