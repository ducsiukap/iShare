package vn.ishare.group.dto.response;

import org.jspecify.annotations.Nullable;

public record JoinOptions(
	long groupId,
	@Nullable String joinQuestion,
	String mode,
	String myState,
	@Nullable Long myRequestId
) {}
