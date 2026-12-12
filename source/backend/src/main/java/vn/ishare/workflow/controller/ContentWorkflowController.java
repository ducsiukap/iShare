package vn.ishare.workflow.controller;

import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.workflow.dto.response.SubmitPostView;
import vn.ishare.workflow.service.interfaces.ContentWorkflowService;

@RestController
@RequestMapping("/api/v1/posts")
public class ContentWorkflowController {

	private final ContentWorkflowService workflowService;

	public ContentWorkflowController(ContentWorkflowService workflowService) {
		this.workflowService = workflowService;
	}

	@PostMapping("/{postId}/submit")
	public ApiResponse<SubmitPostView> submit(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId) {
		return new ApiResponse<>(200, "Đã gửi bài viết", workflowService.submit(actor, postId));
	}
}
