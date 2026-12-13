package vn.ishare.group.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.enums.GroupPrivacy;
import vn.ishare.group.enums.GroupRole;

public record CreatedGroupView(
	long id,
	String name,
	@Nullable String description,
	GroupPrivacy privacy,
	GroupRole role,
	Instant joinedAt,
	String inviteLink
) {}
