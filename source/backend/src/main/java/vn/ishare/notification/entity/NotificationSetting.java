package vn.ishare.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(
	name = "notification_settings",
	uniqueConstraints = @UniqueConstraint(
		name = "ux_notification_settings_user",
		columnNames = {"user_id"}
	)
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationSetting {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "is_all_chat_muted", nullable = false)
	private boolean isAllChatMuted;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	private @Nullable User user;

	public NotificationSetting(
		boolean isAllChatMuted,
		User user) {
		validateUser(user);
		this.isAllChatMuted = isAllChatMuted;
		changeUser(user);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null && value.getNotificationSetting() != null && !sameRow(value.getNotificationSetting(), this, NotificationSetting::getId))
		throw new IllegalStateException("Quan hệ notificationSetting đã có đối tượng khác");
		if (user != null) user.getNotificationSetting();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null) value.linkNotificationSetting(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null) previous.unlinkNotificationSetting(this);
		if (value != null) value.linkNotificationSetting(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	/** Creates a NotificationSetting without hydrating inverse associations. */
	public static NotificationSetting create(boolean isAllChatMuted, User user) {
		NotificationSetting entity = new NotificationSetting();
		entity.isAllChatMuted = isAllChatMuted;
		entity.user = Objects.requireNonNull(user, "Quan hệ user không được trống");
		return entity;
	}

	public void setAllChatMuted(boolean isAllChatMuted) {
		this.isAllChatMuted = isAllChatMuted;
	}
}
