package vn.ishare.workflow.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.group.dto.request.GroupContentRemovalRequest;
import vn.ishare.group.dto.request.GroupSettingsRequest;
import vn.ishare.group.dto.request.InviteUserRequest;
import vn.ishare.group.dto.request.JoinRequest;
import vn.ishare.group.dto.request.LeaveRequest;
import vn.ishare.group.dto.request.QueueDecisionRequest;
import vn.ishare.group.dto.request.QueueRejectRequest;
import vn.ishare.group.dto.request.SetGroupRoleRequest;
import vn.ishare.group.dto.response.GroupContentRemovalView;
import vn.ishare.group.dto.response.GroupKickView;
import vn.ishare.group.dto.response.GroupLeaveView;
import vn.ishare.group.dto.response.GroupRoleView;
import vn.ishare.group.dto.response.GroupSettingsView;
import vn.ishare.group.dto.response.InviteReceipt;
import vn.ishare.group.dto.response.JoinDecisionView;
import vn.ishare.group.dto.response.JoinOutcome;
import vn.ishare.group.dto.response.QueueCommandView;
import vn.ishare.workflow.service.impl.GroupContentRemovalWorkflowImpl;
import vn.ishare.workflow.service.impl.GroupQueueWorkflowImpl;
import vn.ishare.workflow.service.interfaces.GroupMembershipWorkflow;
import vn.ishare.workflow.service.interfaces.GroupSettingsWorkflow;

@RestController
@RequestMapping(ApiPaths.V1 + "/groups")
public class GroupWorkflowController {

	private final GroupSettingsWorkflow settingsWorkflow;
	private final GroupMembershipWorkflow membershipWorkflow;
	private final GroupQueueWorkflowImpl queueWorkflow;
	private final GroupContentRemovalWorkflowImpl contentRemovalWorkflow;

	public GroupWorkflowController(
		GroupSettingsWorkflow settingsWorkflow,
		GroupMembershipWorkflow membershipWorkflow,
		GroupQueueWorkflowImpl queueWorkflow,
		GroupContentRemovalWorkflowImpl contentRemovalWorkflow) {
		this.settingsWorkflow = settingsWorkflow;
		this.membershipWorkflow = membershipWorkflow;
		this.queueWorkflow = queueWorkflow;
		this.contentRemovalWorkflow = contentRemovalWorkflow;
	}

	@PatchMapping("/{groupId}/settings")
	public ResponseEntity<ApiResponse<GroupSettingsView>> updateSettings(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@Valid @RequestBody GroupSettingsRequest request) {
		return ApiResponse.of(HttpStatus.OK, "Đã cập nhật cài đặt nhóm",
			settingsWorkflow.updateSettings(actor, groupId, request));
	}

	@PostMapping("/{groupId}/join")
	public ResponseEntity<ApiResponse<JoinOutcome>> join(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@RequestBody(required = false) @Nullable JoinRequest request) {
		JoinRequest effective = request != null ? request : new JoinRequest(null);
		return ApiResponse.of(HttpStatus.OK, "Thành công",
			membershipWorkflow.join(actor, groupId, effective));
	}

	@PostMapping("/{groupId}/invites")
	public ResponseEntity<ApiResponse<InviteReceipt>> invite(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@Valid @RequestBody InviteUserRequest request) {
		return ApiResponse.of(HttpStatus.OK, "Đã gửi lời mời vào nhóm",
			membershipWorkflow.invite(actor, groupId, request));
	}

	@PostMapping("/{groupId}/join-requests/{requestId}/approve")
	public ResponseEntity<ApiResponse<JoinDecisionView>> approveJoin(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@PathVariable long requestId) {
		return ApiResponse.of(HttpStatus.OK, "Đã duyệt yêu cầu tham gia",
			membershipWorkflow.approveJoin(actor, groupId, requestId));
	}

	@PutMapping("/{groupId}/members/{userId}/role")
	public ResponseEntity<ApiResponse<GroupRoleView>> setRole(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@PathVariable long userId,
		@Valid @RequestBody SetGroupRoleRequest request) {
		return ApiResponse.of(HttpStatus.OK, "Đã cập nhật vai trò thành viên",
			membershipWorkflow.setRole(actor, groupId, userId, request));
	}

	@DeleteMapping("/{groupId}/members/{userId}")
	public ResponseEntity<ApiResponse<GroupKickView>> kick(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@PathVariable long userId) {
		return ApiResponse.of(HttpStatus.OK, "Đã xóa thành viên khỏi nhóm",
			membershipWorkflow.kick(actor, groupId, userId));
	}

	@PostMapping("/{groupId}/leave")
	public ResponseEntity<ApiResponse<GroupLeaveView>> leave(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@RequestBody(required = false) @Nullable LeaveRequest request) {
		LeaveRequest effective = request != null ? request : new LeaveRequest(null, null);
		return ApiResponse.of(HttpStatus.OK, "Đã rời nhóm",
			membershipWorkflow.leave(actor, groupId, effective));
	}

	@PostMapping("/{groupId}/queue/{postId}/approve")
	public ResponseEntity<ApiResponse<QueueCommandView>> approvePost(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@PathVariable long postId,
		@Valid @RequestBody QueueDecisionRequest request) {
		return ApiResponse.of(HttpStatus.OK, "Đã duyệt bài viết",
			queueWorkflow.approve(actor, groupId, postId, request.reviewVersion(), request.holdVersion()));
	}

	@PostMapping("/{groupId}/queue/{postId}/reject")
	public ResponseEntity<ApiResponse<QueueCommandView>> rejectPost(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@PathVariable long postId,
		@Valid @RequestBody QueueRejectRequest request) {
		return ApiResponse.of(HttpStatus.OK, "Đã từ chối bài viết",
			queueWorkflow.reject(actor, groupId, postId, request.reviewVersion(), request.holdVersion(), request.reason()));
	}

	@PostMapping("/{groupId}/content-removals")
	public ResponseEntity<ApiResponse<GroupContentRemovalView>> removeContent(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@Valid @RequestBody GroupContentRemovalRequest request) {
		return ApiResponse.of(HttpStatus.OK, "Đã gỡ nội dung khỏi nhóm",
			contentRemovalWorkflow.remove(actor, groupId, request.targetType(), request.targetId()));
	}
}
