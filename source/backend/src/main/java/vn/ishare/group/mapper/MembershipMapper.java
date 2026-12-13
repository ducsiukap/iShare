package vn.ishare.group.mapper;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.group.dto.response.GroupKickView;
import vn.ishare.group.dto.response.GroupLeaveView;
import vn.ishare.group.dto.response.GroupMemberView;
import vn.ishare.group.dto.response.GroupRoleView;
import vn.ishare.group.dto.response.LeavePreview;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.spi.GroupUserPort.PresentedUser;

@Component
public class MembershipMapper {

	public GroupRoleView role(GroupMember member, long targetUserId) {
		return new GroupRoleView(
			member.getId() != null ? member.getId() : 0L,
			targetUserId,
			member.getRole(),
			member.getJoinedAt(),
			member.getModAppointedAt());
	}

	public GroupKickView kicked(long groupId, long targetUserId) {
		return new GroupKickView(groupId, targetUserId, false);
	}

	public LeavePreview leavePreview(
		long groupId,
		GroupRole myRole,
		boolean requiresSuccessor,
		boolean requiresDeleteConfirmation,
		List<GroupMember> candidates,
		Map<Long, PresentedUser> presented) {
		List<GroupMemberView> views = candidates.stream().map(m -> {
			long uid = m.getUser() != null && m.getUser().getId() != null ? m.getUser().getId() : 0L;
			PresentedUser pu = presented.get(uid);
			return new GroupMemberView(
				m.getId() != null ? m.getId() : 0L,
				uid,
				pu != null ? pu.displayName() : "Thành viên",
				pu != null ? pu.username() : null,
				pu != null ? pu.avatarUrl() : null,
				pu != null ? pu.profileUrl() : null,
				m.getRole(),
				m.getJoinedAt(),
				m.getModAppointedAt(),
				List.of());
		}).toList();
		return new LeavePreview(groupId, myRole, requiresSuccessor, requiresDeleteConfirmation, views);
	}

	public GroupLeaveView left(long groupId, boolean groupDeleted, @Nullable Long newOwnerId) {
		return new GroupLeaveView(groupId, true, groupDeleted, newOwnerId);
	}
}
