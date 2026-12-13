package vn.ishare.group.spi;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;

/**
 * Layer-5 SPI port from group to user without importing user services or repositories directly.
 */
public interface GroupUserPort {

	ActorContext requireActiveActor(@Nullable CurrentUser principal);

	Optional<ActorContext> optionalViewer(@Nullable CurrentUser principal);

	User lockUser(long userId);

	List<User> lockUsersAsc(List<Long> userIds);

	boolean userExists(long userId);

	Map<Long, PresentedUser> presentUsers(Set<Long> userIds, @Nullable CurrentUser viewer);

	record ActorContext(long userId, UserRole role) {
		public boolean isAdmin() {
			return role == UserRole.ADMIN;
		}

		public boolean isModeratorOrAdmin() {
			return role == UserRole.MODERATOR || role == UserRole.ADMIN;
		}
	}

	record PresentedUser(
		long userId,
		AccountStatus accountStatus,
		String displayName,
		@Nullable String username,
		@Nullable String avatarUrl,
		@Nullable String profileUrl) {}
}
