package vn.ishare.group.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.group.dto.response.GroupInviteLinkView;
import vn.ishare.group.dto.response.InvitePreview;
import vn.ishare.group.dto.response.JoinBlockPage;
import vn.ishare.group.dto.response.JoinBlockView;
import vn.ishare.group.dto.response.JoinDecisionView;
import vn.ishare.group.dto.response.JoinOptions;
import vn.ishare.group.dto.response.JoinOutcome;
import vn.ishare.group.dto.response.JoinRequestPage;
import vn.ishare.group.service.interfaces.GroupInviteService;
import vn.ishare.group.service.interfaces.JoinBlockService;
import vn.ishare.group.service.interfaces.JoinReviewService;
import vn.ishare.group.service.interfaces.JoinService;

@RestController
@RequestMapping(ApiPaths.V1)
public class GroupJoinController {

	private final JoinService joinService;
	private final GroupInviteService inviteService;
	private final JoinReviewService reviewService;
	private final JoinBlockService blockService;

	public GroupJoinController(
		JoinService joinService,
		GroupInviteService inviteService,
		JoinReviewService reviewService,
		JoinBlockService blockService) {
		this.joinService = joinService;
		this.inviteService = inviteService;
		this.reviewService = reviewService;
		this.blockService = blockService;
	}

	@GetMapping("/groups/{groupId}/join-options")
	public ResponseEntity<ApiResponse<JoinOptions>> joinOptions(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId) {
		return ApiResponse.of(HttpStatus.OK, "Thành công", joinService.options(actor, groupId));
	}

	@DeleteMapping("/groups/{groupId}/join-requests/{requestId}")
	public ResponseEntity<ApiResponse<JoinOutcome>> withdraw(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@PathVariable long requestId) {
		return ApiResponse.of(HttpStatus.OK, "Đã rút yêu cầu tham gia",
			joinService.withdraw(actor, groupId, requestId));
	}

	@GetMapping("/groups/{groupId}/invite-link")
	public ResponseEntity<ApiResponse<GroupInviteLinkView>> inviteLink(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId) {
		return ApiResponse.of(HttpStatus.OK, "Thành công", inviteService.getLink(actor, groupId));
	}

	@GetMapping("/group-invites/{code}")
	public ResponseEntity<ApiResponse<InvitePreview>> previewInvite(
		HttpServletRequest request,
		@PathVariable String code) {
		Object state = request.getAttribute(CurrentUser.class.getName());
		CurrentUser viewer = state instanceof CurrentUser verified ? verified : null;
		return ApiResponse.of(HttpStatus.OK, "Thành công", inviteService.preview(viewer, code));
	}

	@GetMapping("/groups/{groupId}/join-requests")
	public ResponseEntity<ApiResponse<JoinRequestPage>> listJoinRequests(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@RequestParam(required = false) @Nullable String cursor) {
		return ApiResponse.of(HttpStatus.OK, "Thành công",
			reviewService.listPending(actor, groupId, cursor));
	}

	@PostMapping("/groups/{groupId}/join-requests/{requestId}/reject")
	public ResponseEntity<ApiResponse<JoinDecisionView>> reject(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@PathVariable long requestId) {
		return ApiResponse.of(HttpStatus.OK, "Đã từ chối yêu cầu tham gia",
			reviewService.reject(actor, groupId, requestId));
	}

	@GetMapping("/groups/{groupId}/blocks")
	public ResponseEntity<ApiResponse<JoinBlockPage>> listBlocks(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@RequestParam(required = false) @Nullable String cursor) {
		return ApiResponse.of(HttpStatus.OK, "Thành công",
			blockService.list(actor, groupId, cursor));
	}

	@PutMapping("/groups/{groupId}/blocks/{userId}")
	public ResponseEntity<ApiResponse<JoinBlockView>> block(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@PathVariable long userId) {
		return ApiResponse.of(HttpStatus.OK, "Đã chặn yêu cầu tham gia",
			blockService.setBlocked(actor, groupId, userId, true));
	}

	@DeleteMapping("/groups/{groupId}/blocks/{userId}")
	public ResponseEntity<ApiResponse<JoinBlockView>> unblock(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@PathVariable long userId) {
		return ApiResponse.of(HttpStatus.OK, "Đã bỏ chặn yêu cầu tham gia",
			blockService.setBlocked(actor, groupId, userId, false));
	}
}
