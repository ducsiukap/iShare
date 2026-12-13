package vn.ishare.notification.spi;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.enums.EmailEventType;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;

/**
 * Port from notification (layer 7) to user (layer 2) for session/account gates,
 * safe actor presentation, lock ordering, and email recipient lookup.
 */
public interface NotificationUserPort {

	ActorContext requireNotificationReader(@Nullable CurrentUser principal);

	ActorContext requireAuthenticated(@Nullable CurrentUser principal);

	User lockActorReference(@Nullable CurrentUser principal);

	Optional<RecipientDeliveryContext> deliveryContext(long userId);

	Map<Long, PublicActor> publicActors(Set<Long> actorIds, @Nullable CurrentUser viewer);

	Optional<String> deliveryRecipient(long userId, EmailEventType emailEventType, @Nullable Instant lifecycleCycle);

	record ActorContext(long userId, UserRole role) {
		public boolean isStaff() {
			return role == UserRole.MODERATOR || role == UserRole.ADMIN;
		}
	}

	record RecipientDeliveryContext(long userId, AccountStatus accountStatus) {}

	record PublicActor(long userId, String displayName, @Nullable String avatarUrl, boolean deleted, boolean deactivated) {}
}
