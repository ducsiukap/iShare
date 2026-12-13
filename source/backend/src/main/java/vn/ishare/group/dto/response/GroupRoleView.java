package vn.ishare.group.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.enums.GroupRole;

public record GroupRoleView(
	long memberId,
	long userId,
	GroupRole role,
	Instant joinedAt,
	@Nullable Instant modAppointedAt
) {}
