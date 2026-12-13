package vn.ishare.group.dto.response;

import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.enums.GroupRole;

public record GroupMemberPage(
	List<GroupMemberView> items,
	@Nullable String nextCursor,
	@Nullable GroupRole viewerRole
) {}
