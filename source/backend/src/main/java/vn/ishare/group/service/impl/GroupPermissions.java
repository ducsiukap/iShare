package vn.ishare.group.service.impl;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupJoinRequest;
import vn.ishare.group.enums.GroupModState;
import vn.ishare.group.enums.GroupRole;

@Component
public class GroupPermissions {

	public void requireVisibleGroup(Group group) {
		if (group.isDeleted() || group.getModState() == GroupModState.HIDDEN) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm");
		}
	}

	public void requireNotLocked(Group group) {
		if (group.getModState() == GroupModState.LOCKED) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Nhóm đang bị khóa");
		}
	}

	public void requireOwner(Group group, @Nullable GroupRole role) {
		requireVisibleGroup(group);
		if (role != GroupRole.OWNER) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ chủ nhóm mới có quyền thực hiện");
		}
	}

	public void requireOwnerWrite(Group group, @Nullable GroupRole role) {
		requireOwner(group, role);
		requireNotLocked(group);
	}

	public void requireJoin(Group group, @Nullable GroupRole currentRole, boolean blocked) {
		requireVisibleGroup(group);
		requireNotLocked(group);
		if (currentRole != null) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Bạn đã là thành viên của nhóm");
		}
		if (blocked) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bạn đã bị chặn gửi yêu cầu tham gia nhóm này");
		}
	}

	public void requireOwnWithdraw(Group group, GroupJoinRequest request, long actorId) {
		requireVisibleGroup(group);
		// GAP-SC-M11-004 resolved: own withdraw is allowed even when LOCKED
		long requesterId = request.getRequester() != null && request.getRequester().getId() != null
			? request.getRequester().getId() : 0L;
		if (requesterId != actorId) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ có thể rút yêu cầu của chính mình");
		}
	}

	public void requireMemberInvite(Group group, @Nullable GroupRole role) {
		requireVisibleGroup(group);
		if (role == null) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ thành viên hiện tại mới có quyền mời");
		}
		requireNotLocked(group);
	}

	public void requireJoinReviewerRead(Group group, @Nullable GroupRole role) {
		requireVisibleGroup(group);
		if (role != GroupRole.OWNER && role != GroupRole.GROUP_MOD) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không đủ quyền xem yêu cầu tham gia");
		}
	}

	public void requireJoinReviewerWrite(Group group, @Nullable GroupRole role) {
		requireJoinReviewerRead(group, role);
		requireNotLocked(group);
	}

	public void requireBlocksRead(Group group, @Nullable GroupRole role) {
		requireVisibleGroup(group);
		// GAP-SC-M11-004 resolved: authorized block-list read is allowed even when LOCKED
		if (role != GroupRole.OWNER && role != GroupRole.GROUP_MOD) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không đủ quyền xem danh sách chặn");
		}
	}

	public void requireBlocksWrite(Group group, @Nullable GroupRole role) {
		requireBlocksRead(group, role);
		requireNotLocked(group);
	}

	public void requireOwnerRoleChange(Group group, @Nullable GroupRole actorRole, long actorId, long targetId) {
		requireOwnerWrite(group, actorRole);
		if (actorId == targetId) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Không thể tự thay đổi vai trò của chính mình");
		}
	}

	public void requireKick(
		Group group,
		@Nullable GroupRole actorRole,
		@Nullable GroupRole targetRole,
		long actorId,
		long targetId) {
		requireVisibleGroup(group);
		if (actorRole != GroupRole.OWNER && actorRole != GroupRole.GROUP_MOD) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không đủ quyền xóa thành viên");
		}
		requireNotLocked(group);
		if (actorId == targetId) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Không thể tự kick chính mình");
		}
		if (targetRole == null) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Người dùng không còn là thành viên nhóm");
		}
		if (targetRole == GroupRole.OWNER) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không thể kick chủ nhóm");
		}
		if (actorRole == GroupRole.GROUP_MOD && targetRole == GroupRole.GROUP_MOD) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Quản trị viên nhóm không thể kick quản trị viên khác");
		}
	}

	public void requireLeave(Group group, @Nullable GroupRole actorRole) {
		requireVisibleGroup(group);
		if (actorRole == null) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bạn không phải thành viên nhóm này");
		}
		if (actorRole == GroupRole.OWNER) {
			requireNotLocked(group);
		}
	}

	public void requireQueueRead(Group group, @Nullable GroupRole role) {
		requireVisibleGroup(group);
		if (role != GroupRole.OWNER && role != GroupRole.GROUP_MOD) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không đủ quyền xem hàng chờ duyệt bài");
		}
	}

	public void requireQueueWrite(Group group, @Nullable GroupRole role) {
		requireQueueRead(group, role);
		requireNotLocked(group);
	}

	public void requireRemoval(
		Group group,
		@Nullable GroupRole actorRole,
		@Nullable GroupRole authorRole,
		long actorId,
		long authorId) {
		requireVisibleGroup(group);
		if (actorRole != GroupRole.OWNER && actorRole != GroupRole.GROUP_MOD) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không đủ quyền gỡ nội dung nhóm");
		}
		requireNotLocked(group);
		// GAP-SC-M11-003 seam: self-removal under group authority is not silently fabricated
		if (actorId == authorId) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không thể dùng quyền quản trị nhóm để gỡ nội dung của chính mình");
		}
		if (authorRole == GroupRole.OWNER) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không thể gỡ nội dung của chủ nhóm");
		}
		if (actorRole == GroupRole.GROUP_MOD && authorRole == GroupRole.GROUP_MOD) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Quản trị viên nhóm không thể gỡ nội dung của quản trị viên khác");
		}
	}
}
