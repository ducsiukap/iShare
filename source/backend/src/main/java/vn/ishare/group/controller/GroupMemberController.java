package vn.ishare.group.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.group.dto.response.GroupMemberPage;
import vn.ishare.group.dto.response.LeavePreview;
import vn.ishare.group.service.interfaces.MembershipQueryService;
import vn.ishare.group.service.interfaces.MembershipService;

@RestController
@RequestMapping(ApiPaths.V1 + "/groups/{groupId}")
public class GroupMemberController {

	private final MembershipQueryService memberQueryService;
	private final MembershipService membershipService;

	public GroupMemberController(
		MembershipQueryService memberQueryService,
		MembershipService membershipService) {
		this.memberQueryService = memberQueryService;
		this.membershipService = membershipService;
	}

	@GetMapping("/members")
	public ResponseEntity<ApiResponse<GroupMemberPage>> members(
		HttpServletRequest request,
		@PathVariable long groupId,
		@RequestParam(required = false) @Nullable String cursor) {
		Object state = request.getAttribute(CurrentUser.class.getName());
		CurrentUser viewer = state instanceof CurrentUser verified ? verified : null;
		GroupMemberPage page = memberQueryService.members(viewer, groupId, cursor);
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Thành công", page));
	}

	@GetMapping("/leave-preview")
	public ResponseEntity<ApiResponse<LeavePreview>> leavePreview(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId) {
		return ApiResponse.of(HttpStatus.OK, "Thành công",
			membershipService.leavePreview(actor, groupId));
	}
}
