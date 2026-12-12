package vn.ishare.workflow.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.request.PollDeadlineRequest;
import vn.ishare.post.dto.request.PollOptionRequest;
import vn.ishare.post.dto.response.PollView;
import vn.ishare.workflow.service.interfaces.PollWorkflow;

@RestController
@RequestMapping("/api/v1/posts")
public class PollController {

	private final PollWorkflow pollWorkflow;

	public PollController(PollWorkflow pollWorkflow) {
		this.pollWorkflow = pollWorkflow;
	}

	@PatchMapping("/{postId}/poll/deadline")
	public ResponseEntity<ApiResponse<PollView>> changeDeadline(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId,
		@Valid @RequestBody PollDeadlineRequest request) {
		PollView view = pollWorkflow.changeDeadline(actor, postId, request.expiresAt());
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Đã cập nhật thời hạn bình chọn", view));
	}

	@PostMapping("/{postId}/poll/close")
	public ResponseEntity<ApiResponse<PollView>> closeNow(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId) {
		PollView view = pollWorkflow.closeNow(actor, postId);
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Đã kết thúc bình chọn", view));
	}

	@PostMapping("/{postId}/poll/options")
	public ResponseEntity<ApiResponse<PollView>> appendOption(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId,
		@Valid @RequestBody PollOptionRequest request) {
		PollView view = pollWorkflow.appendOption(actor, postId, request.label());
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Đã thêm lựa chọn bình chọn", view));
	}
}
