package vn.ishare.group.mapper;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.group.dto.response.JoinOptions;
import vn.ishare.group.dto.response.JoinOutcome;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupJoinRequest;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupRole;

@Component
public class JoinMapper {

	public JoinOptions options(Group group, @Nullable GroupRole role, @Nullable Long pendingRequestId) {
		long groupId = group.getId() != null ? group.getId() : 0L;
		String myState = role != null ? "JOINED" : (pendingRequestId != null ? "PENDING" : "OUTSIDE");
		String mode = group.isInstantJoin() ? "INSTANT" : "REQUEST";
		return new JoinOptions(groupId, group.getJoinQuestion(), mode, myState, pendingRequestId);
	}

	public JoinOutcome joined(GroupMember member) {
		return new JoinOutcome("JOINED", null, member.getId(), member.getJoinedAt());
	}

	public JoinOutcome pending(GroupJoinRequest request) {
		return new JoinOutcome("PENDING", request.getId(), null, null);
	}

	public JoinOutcome withdrawn(GroupJoinRequest request) {
		return new JoinOutcome("WITHDRAWN", request.getId(), null, null);
	}
}
