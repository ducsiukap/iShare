package vn.ishare.group.dto.response;

public record GroupContentRemovalView(
	long groupId,
	String targetType,
	long targetId,
	boolean isRemovedFromGroup,
	boolean changed
) {}
