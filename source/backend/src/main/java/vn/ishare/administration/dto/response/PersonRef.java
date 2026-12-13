package vn.ishare.administration.dto.response;

import org.jspecify.annotations.Nullable;

import vn.ishare.user.dto.response.UserSummary;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;

/**
 * A person named on a staff screen: enough to show the avatar and to link to the sanctions page. The role lets the
 * screen skip the link where the viewer may not open that page (see {@code CaseAccessPolicy.canViewSanctions}).
 */
public record PersonRef(long userId, @Nullable String username, String displayName, @Nullable String avatarUrl, AccountStatus status, UserRole role) {

	public static PersonRef of(UserSummary user) {
		return new PersonRef(user.userId(), user.username(), user.displayName() == null ? "" : user.displayName(), user.avatarUrl(), user.status(), user.role());
	}
}
