package vn.ishare.group.service.impl;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.group.entity.Group;
import vn.ishare.group.enums.GroupAction;
import vn.ishare.group.enums.GroupModState;
import vn.ishare.group.enums.GroupPrivacy;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.spi.GroupUserPort.ActorContext;

@Component
public class GroupReadPolicy {

	public void requireNormalRead(@Nullable ActorContext viewer, Group group, @Nullable GroupRole role) {
		if (group.isDeleted() || group.getModState() == GroupModState.HIDDEN) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm");
		}
		if (group.getPrivacy() == GroupPrivacy.PRIVATE && role == null) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm");
		}
	}

	public List<GroupAction> allowedActions(
		@Nullable ActorContext viewer,
		Group group,
		@Nullable GroupRole role,
		boolean hasPendingJoinRequest) {
		List<GroupAction> actions = new ArrayList<>();
		boolean locked = group.getModState() == GroupModState.LOCKED;

		if (viewer == null) {
			return actions;
		}
		if (role == null) {
			if (!locked) {
				if (hasPendingJoinRequest) {
					actions.add(GroupAction.WITHDRAW_JOIN);
				} else {
					actions.add(GroupAction.JOIN);
				}
			} else if (hasPendingJoinRequest) {
				actions.add(GroupAction.WITHDRAW_JOIN);
			}
			return actions;
		}

		if (!locked) {
			actions.add(GroupAction.POST);
			actions.add(GroupAction.INVITE);
		}
		if (role == GroupRole.OWNER) {
			actions.add(GroupAction.MANAGE_MEMBERS);
			actions.add(GroupAction.MANAGE_REQUESTS);
			actions.add(GroupAction.MANAGE_BLOCKS);
			actions.add(GroupAction.MANAGE_QUEUE);
			if (!locked) {
				actions.add(GroupAction.EDIT_SETTINGS);
				actions.add(GroupAction.DELETE_GROUP);
				actions.add(GroupAction.LEAVE);
			}
		} else if (role == GroupRole.GROUP_MOD) {
			actions.add(GroupAction.MANAGE_MEMBERS);
			actions.add(GroupAction.MANAGE_REQUESTS);
			actions.add(GroupAction.MANAGE_BLOCKS);
			actions.add(GroupAction.MANAGE_QUEUE);
			actions.add(GroupAction.LEAVE);
		} else {
			actions.add(GroupAction.LEAVE);
		}
		return List.copyOf(actions);
	}
}
