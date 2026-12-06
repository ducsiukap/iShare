package vn.ishare.statistics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
@Table(name = "earned_titles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EarnedTitle {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "week", nullable = false, columnDefinition = "timestamptz")
	private Instant week;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private @Nullable User user;

	@OneToMany(mappedBy = "earnedTitle", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Notification> notificationsByEarnedTitle = new ArrayList<>();

	public EarnedTitle(
		Instant week,
		User user) {
		Objects.requireNonNull(week, "Trường week không được trống");
		validateUser(user);
		this.week = week;
		changeUser(user);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null) value.getEarnedTitlesByUser().size();
		if (user != null) user.getEarnedTitlesByUser().size();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null) value.linkEarnedTitlesByUser(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null) previous.unlinkEarnedTitlesByUser(this);
		if (value != null) value.linkEarnedTitlesByUser(this);
	}

	public List<Notification> getNotificationsByEarnedTitle() {
		return Collections.unmodifiableList(notificationsByEarnedTitle);
	}

	public void addToNotificationsByEarnedTitle(Notification value) {
		Objects.requireNonNull(value).changeEarnedTitle(this);
	}

	public void removeFromNotificationsByEarnedTitle(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesEarnedTitle(this)) value.changeEarnedTitle(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkNotificationsByEarnedTitle(Notification value) {
		Objects.requireNonNull(value);
		if (!value.referencesEarnedTitle(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByEarnedTitle.stream().noneMatch(item -> sameRow(item, value, Notification::getId))) notificationsByEarnedTitle.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkNotificationsByEarnedTitle(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesEarnedTitle(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByEarnedTitle.stream().anyMatch(item -> sameRow(item, value, Notification::getId) && item.referencesEarnedTitle(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		notificationsByEarnedTitle.removeIf(item -> sameRow(item, value, Notification::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
