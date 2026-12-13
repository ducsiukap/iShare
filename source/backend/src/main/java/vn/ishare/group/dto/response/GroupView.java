package vn.ishare.group.dto.response;

import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.enums.GroupAction;
import vn.ishare.group.enums.GroupModState;
import vn.ishare.group.enums.GroupPrivacy;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.post.dto.response.PostDetailView;

public record GroupView(
	long id,
	String name,
	@Nullable String description,
	GroupPrivacy privacy,
	GroupModState modState,
	boolean isPreApprovalOn,
	boolean isAnonymousOn,
	@Nullable GroupRole viewerRole,
	List<PostDetailView> posts,
	@Nullable String nextCursor,
	List<GroupAction> allowedActions
) {}
