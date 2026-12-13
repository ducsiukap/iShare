package vn.ishare.group.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.enums.GroupModState;
import vn.ishare.group.enums.GroupPrivacy;
import vn.ishare.group.enums.GroupRole;

public record GroupCardView(
	long id,
	String name,
	@Nullable String description,
	GroupPrivacy privacy,
	GroupModState modState,
	Instant createdAt,
	long memberCount,
	@Nullable GroupRole viewerRole
) {}
