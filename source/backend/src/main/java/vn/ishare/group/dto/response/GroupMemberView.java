package vn.ishare.group.dto.response;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.enums.GroupMemberAction;
import vn.ishare.group.enums.GroupRole;

public record GroupMemberView(
	long memberId,
	@Nullable Long userId,
	String displayName,
	@Nullable String username,
	@Nullable String avatarUrl,
	@Nullable String profileUrl,
	GroupRole role,
	Instant joinedAt,
	@Nullable Instant modAppointedAt,
	List<GroupMemberAction> allowedActions
) {}
