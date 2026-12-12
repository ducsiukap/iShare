package vn.ishare.workflow.controller;

import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.workflow.dto.response.SummaryView;
import vn.ishare.workflow.service.interfaces.PostSummaryWorkflow;

@RestController
@RequestMapping("/api/v1/posts")
public class PostSummaryController {

	private final PostSummaryWorkflow workflow;

	public PostSummaryController(PostSummaryWorkflow workflow) {
		this.workflow = workflow;
	}

	@PostMapping("/{postId}/summary")
	public ApiResponse<SummaryView> summarize(
		@PathVariable long postId,
		@Parameter(hidden = true) CurrentUser actor) {
		return new ApiResponse<>(200, "Tóm tắt bài viết thành công", workflow.request(actor, postId));
	}
}
