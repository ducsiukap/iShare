package vn.ishare.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.notification.entity.Notification;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(
	name = "counted_upvoters",
	uniqueConstraints = @UniqueConstraint(
		name = "ux_counted_upvoters_notification_upvoter",
		columnNames = {"notification_id", "upvoter_id"}
	)
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CountedUpvoter {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "notification_id", nullable = false)
	private @Nullable Notification notification;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "upvoter_id", nullable = false)
	private @Nullable User upvoter;

	public CountedUpvoter(
		Notification notification,
		User upvoter) {
		validateNotification(notification);
		validateUpvoter(upvoter);
		changeNotification(notification);
		changeUpvoter(upvoter);
	}

	private void validateNotification(@Nullable Notification value) {
		Objects.requireNonNull(value, "Quan hệ notification không được trống");
		if (value != null) value.getCountedUpvoters().size();
		if (notification != null) notification.getCountedUpvoters().size();
	}

	public boolean referencesNotification(@Nullable Notification value) {
		return sameRow(notification, value, Notification::getId);
	}

	public void changeNotification(@Nullable Notification value) {
		validateNotification(value);
		if (sameRow(notification, value, Notification::getId)) {
			if (value != null) value.linkCountedUpvoters(this);
			return;
		}
		Notification previous = notification;
		notification = value;
		if (previous != null) previous.unlinkCountedUpvoters(this);
		if (value != null) value.linkCountedUpvoters(this);
	}

	private void validateUpvoter(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ upvoter không được trống");
		if (value != null) value.getCountedUpvotersByUpvoter().size();
		if (upvoter != null) upvoter.getCountedUpvotersByUpvoter().size();
	}

	public boolean referencesUpvoter(@Nullable User value) {
		return sameRow(upvoter, value, User::getId);
	}

	public void changeUpvoter(@Nullable User value) {
		validateUpvoter(value);
		if (sameRow(upvoter, value, User::getId)) {
			if (value != null) value.linkCountedUpvotersByUpvoter(this);
			return;
		}
		User previous = upvoter;
		upvoter = value;
		if (previous != null) previous.unlinkCountedUpvotersByUpvoter(this);
		if (value != null) value.linkCountedUpvotersByUpvoter(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	/** Creates a CountedUpvoter without hydrating inverse collections. */
	public static CountedUpvoter create(Notification notification, User upvoter) {
		CountedUpvoter entity = new CountedUpvoter();
		entity.notification = Objects.requireNonNull(notification, "Quan hệ notification không được trống");
		entity.upvoter = Objects.requireNonNull(upvoter, "Quan hệ upvoter không được trống");
		return entity;
	}
}
