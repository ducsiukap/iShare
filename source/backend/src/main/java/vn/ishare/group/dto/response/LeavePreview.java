package vn.ishare.group.dto.response;

import java.util.List;
import vn.ishare.group.enums.GroupRole;

public record LeavePreview(
	long groupId,
	GroupRole myRole,
	boolean requiresSuccessor,
	boolean requiresDeleteConfirmation,
	List<GroupMemberView> candidates
) {}
