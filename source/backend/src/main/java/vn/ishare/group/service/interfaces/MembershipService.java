package vn.ishare.group.service.interfaces;

import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.request.LeaveRequest;
import vn.ishare.group.dto.response.GroupKickView;
import vn.ishare.group.dto.response.GroupLeaveView;
import vn.ishare.group.dto.response.GroupRoleView;
import vn.ishare.group.dto.response.LeavePreview;
import vn.ishare.group.entity.Group;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.user.entity.User;

public interface MembershipService {

	RoleTxResult setGroupModerator(@Nullable CurrentUser actor, long groupId, long targetUserId, GroupRole desiredRole);

	KickTxResult kick(@Nullable CurrentUser actor, long groupId, long targetUserId);

	LeavePreview leavePreview(@Nullable CurrentUser actor, long groupId);

	LeaveTxResult leave(@Nullable CurrentUser actor, long groupId, LeaveRequest request);

	record RoleTxResult(
		GroupRoleView view,
		boolean appointed,
		Group group,
		User actorUser,
		User targetUser
	) {}

	record KickTxResult(
		GroupKickView view,
		Group group,
		User actorUser,
		User targetUser
	) {}

	record LeaveTxResult(
		GroupLeaveView view,
		@Nullable Group group,
		@Nullable User actorUser,
		@Nullable User newOwnerUser
	) {}
}
