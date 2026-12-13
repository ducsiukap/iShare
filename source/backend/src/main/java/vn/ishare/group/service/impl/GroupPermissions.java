package vn.ishare.group.service.impl;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.group.entity.Group;
import vn.ishare.group.enums.GroupModState;
import vn.ishare.group.enums.GroupRole;

@Component
public class GroupPermissions {

	public void requireVisibleGroup(Group group) {
		if (group.isDeleted() || group.getModState() == GroupModState.HIDDEN) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm");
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
		if (group.getModState() == GroupModState.LOCKED) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Nhóm đang bị khóa");
		}
	}
}
