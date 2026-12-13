package vn.ishare.group.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.group.dto.request.QueueVersionRequest;
import vn.ishare.group.dto.response.GroupQueuePageView;
import vn.ishare.group.dto.response.QueueCommandView;
import vn.ishare.group.dto.response.QueuePostView;
import vn.ishare.group.service.interfaces.GroupQueueService;

@RestController
@RequestMapping(ApiPaths.V1 + "/groups/{groupId}/queue")
public class GroupQueueController {

	private final GroupQueueService queueService;

	public GroupQueueController(GroupQueueService queueService) {
		this.queueService = queueService;
	}

	@GetMapping
	public ResponseEntity<ApiResponse<GroupQueuePageView>> list(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@RequestParam(required = false) @Nullable String cursor) {
		return ApiResponse.of(HttpStatus.OK, "Thành công", queueService.list(actor, groupId, cursor));
	}

	@PostMapping("/{postId}/open")
	public ResponseEntity<ApiResponse<QueuePostView>> open(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@PathVariable long postId,
		@Valid @RequestBody QueueVersionRequest request) {
		return ApiResponse.of(HttpStatus.OK, "Thành công",
			queueService.open(actor, groupId, postId, request.reviewVersion()));
	}

	@PostMapping("/{postId}/claim")
	public ResponseEntity<ApiResponse<QueueCommandView>> claim(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@PathVariable long postId,
		@Valid @RequestBody QueueVersionRequest request) {
		return ApiResponse.of(HttpStatus.OK, "Đã nhận duyệt bài viết",
			queueService.claim(actor, groupId, postId, request.reviewVersion()));
	}
}
