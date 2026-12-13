package vn.ishare.post.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.post.dto.request.PollVoteRequest;
import vn.ishare.post.dto.response.PollView;
import vn.ishare.post.service.interfaces.PollVoteService;

@RestController
@RequestMapping(ApiPaths.V1 + "/posts")
public class PollVoteController {

	private final PollVoteService voteService;

	public PollVoteController(PollVoteService voteService) {
		this.voteService = voteService;
	}

	@PutMapping("/{postId}/poll/vote")
	public ResponseEntity<ApiResponse<PollView>> vote(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId,
		@Valid @RequestBody PollVoteRequest request) {
		PollView view = voteService.setVote(actor, postId, request.optionIds());
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Đã cập nhật bình chọn", view));
	}
}
