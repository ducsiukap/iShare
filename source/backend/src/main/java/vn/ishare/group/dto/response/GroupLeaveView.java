package vn.ishare.group.dto.response;

import org.jspecify.annotations.Nullable;

public record GroupLeaveView(
	long groupId,
	boolean left,
	boolean groupDeleted,
	@Nullable Long newOwnerId
) {}
