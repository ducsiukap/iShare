package vn.ishare.group.dto.response;

import org.jspecify.annotations.Nullable;
import vn.ishare.group.enums.GroupPrivacy;

public record GroupSettingsView(
	long id,
	String name,
	@Nullable String description,
	GroupPrivacy privacy,
	boolean isPreApprovalOn,
	boolean isAnonymousOn,
	@Nullable String joinQuestion,
	int acceptedCount
) {}
