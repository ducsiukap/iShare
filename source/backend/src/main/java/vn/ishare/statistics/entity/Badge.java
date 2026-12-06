package vn.ishare.statistics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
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
import vn.ishare.statistics.entity.EarnedBadge;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "badges")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Badge {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "name", nullable = false, columnDefinition = "text")
	private String name;

	@Column(name = "threshold", nullable = false)
	private int threshold;

	@OneToMany(mappedBy = "badge", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Notification> notificationsByBadge = new ArrayList<>();

	@OneToMany(mappedBy = "badge", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<EarnedBadge> earnedBadgesByBadge = new ArrayList<>();

	public Badge(
		String name,
		int threshold) {
		Objects.requireNonNull(name, "Trường name không được trống");
		this.name = name;
		this.threshold = threshold;
	}

	public List<Notification> getNotificationsByBadge() {
		return Collections.unmodifiableList(notificationsByBadge);
	}

	public void addToNotificationsByBadge(Notification value) {
		Objects.requireNonNull(value).changeBadge(this);
	}

	public void removeFromNotificationsByBadge(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesBadge(this)) value.changeBadge(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkNotificationsByBadge(Notification value) {
		Objects.requireNonNull(value);
		if (!value.referencesBadge(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByBadge.stream().noneMatch(item -> sameRow(item, value, Notification::getId))) notificationsByBadge.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkNotificationsByBadge(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesBadge(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByBadge.stream().anyMatch(item -> sameRow(item, value, Notification::getId) && item.referencesBadge(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		notificationsByBadge.removeIf(item -> sameRow(item, value, Notification::getId));
	}

	public List<EarnedBadge> getEarnedBadgesByBadge() {
		return Collections.unmodifiableList(earnedBadgesByBadge);
	}

	public void addToEarnedBadgesByBadge(EarnedBadge value) {
		Objects.requireNonNull(value).changeBadge(this);
	}

	public void removeFromEarnedBadgesByBadge(EarnedBadge value) {
		Objects.requireNonNull(value);
		if (value.referencesBadge(this)) value.changeBadge(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkEarnedBadgesByBadge(EarnedBadge value) {
		Objects.requireNonNull(value);
		if (!value.referencesBadge(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (earnedBadgesByBadge.stream().noneMatch(item -> sameRow(item, value, EarnedBadge::getId))) earnedBadgesByBadge.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkEarnedBadgesByBadge(EarnedBadge value) {
		Objects.requireNonNull(value);
		if (value.referencesBadge(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (earnedBadgesByBadge.stream().anyMatch(item -> sameRow(item, value, EarnedBadge::getId) && item.referencesBadge(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		earnedBadgesByBadge.removeIf(item -> sameRow(item, value, EarnedBadge::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
