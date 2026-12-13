package vn.ishare.group.mapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.group.dto.response.GroupMemberPage;
import vn.ishare.group.dto.response.GroupMemberView;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupMemberAction;
import vn.ishare.group.enums.GroupModState;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.spi.GroupUserPort.PresentedUser;
import vn.ishare.user.enums.AccountStatus;

@Component
public class GroupMemberMapper {

	public GroupMemberPage page(
		List<GroupMember> rows,
		Map<Long, PresentedUser> presented,
		Group group,
		@Nullable GroupRole viewerRole,
		long viewerUid,
		@Nullable String nextCursor) {
		boolean locked = group.getModState() == GroupModState.LOCKED;
		List<GroupMemberView> items = rows.stream().map(m -> {
			long uid = m.getUser() != null && m.getUser().getId() != null ? m.getUser().getId() : 0L;
			PresentedUser pu = presented.get(uid);
			boolean deleted = pu != null && pu.accountStatus() == AccountStatus.DELETED;
			String displayName = pu != null ? pu.displayName() : "Thành viên";
			Long exposedUserId = deleted ? null : uid;
			String username = pu != null ? pu.username() : null;
			String avatarUrl = pu != null ? pu.avatarUrl() : null;
			String profileUrl = pu != null ? pu.profileUrl() : null;

			List<GroupMemberAction> actions = new ArrayList<>();
			if (!locked && viewerRole != null && uid != viewerUid) {
				if (viewerRole == GroupRole.OWNER && m.getRole() != GroupRole.OWNER) {
					actions.add(m.getRole() == GroupRole.MEMBER
						? GroupMemberAction.APPOINT_MOD
						: GroupMemberAction.DEMOTE_MOD);
					actions.add(GroupMemberAction.KICK);
				} else if (viewerRole == GroupRole.GROUP_MOD && m.getRole() == GroupRole.MEMBER) {
					actions.add(GroupMemberAction.KICK);
				}
			}

			return new GroupMemberView(
				m.getId() != null ? m.getId() : 0L,
				exposedUserId,
				displayName,
				username,
				avatarUrl,
				profileUrl,
				m.getRole(),
				m.getJoinedAt(),
				m.getModAppointedAt(),
				List.copyOf(actions));
		}).toList();
		return new GroupMemberPage(items, nextCursor, viewerRole);
	}
}
