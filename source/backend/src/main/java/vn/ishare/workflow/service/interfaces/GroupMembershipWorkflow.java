package vn.ishare.workflow.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.request.InviteUserRequest;
import vn.ishare.group.dto.request.JoinRequest;
import vn.ishare.group.dto.request.LeaveRequest;
import vn.ishare.group.dto.request.SetGroupRoleRequest;
import vn.ishare.group.dto.response.GroupKickView;
import vn.ishare.group.dto.response.GroupLeaveView;
import vn.ishare.group.dto.response.GroupRoleView;
import vn.ishare.group.dto.response.InviteReceipt;
import vn.ishare.group.dto.response.JoinDecisionView;
import vn.ishare.group.dto.response.JoinOutcome;

public interface GroupMembershipWorkflow {

	JoinOutcome join(@Nullable CurrentUser actor, long groupId, JoinRequest request);

	InviteReceipt invite(@Nullable CurrentUser actor, long groupId, InviteUserRequest request);

	JoinDecisionView approveJoin(@Nullable CurrentUser actor, long groupId, long requestId);

	GroupRoleView setRole(@Nullable CurrentUser actor, long groupId, long targetUserId, SetGroupRoleRequest request);

	GroupKickView kick(@Nullable CurrentUser actor, long groupId, long targetUserId);

	GroupLeaveView leave(@Nullable CurrentUser actor, long groupId, LeaveRequest request);
}
