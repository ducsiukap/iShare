package vn.ishare.statistics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.statistics.entity.Badge;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "earned_badges")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EarnedBadge {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "achieved_at", nullable = false, columnDefinition = "timestamptz")
	private Instant achievedAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private @Nullable User user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "badge_id", nullable = false)
	private @Nullable Badge badge;

	public EarnedBadge(
		Instant achievedAt,
		User user,
		Badge badge) {
		Objects.requireNonNull(achievedAt, "Trường achievedAt không được trống");
		validateUser(user);
		validateBadge(badge);
		this.achievedAt = achievedAt;
		changeUser(user);
		changeBadge(badge);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null) value.getEarnedBadges().size();
		if (user != null) user.getEarnedBadges().size();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null) value.linkEarnedBadges(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null) previous.unlinkEarnedBadges(this);
		if (value != null) value.linkEarnedBadges(this);
	}

	private void validateBadge(@Nullable Badge value) {
		Objects.requireNonNull(value, "Quan hệ badge không được trống");
		if (value != null) value.getEarnedBadgesByBadge().size();
		if (badge != null) badge.getEarnedBadgesByBadge().size();
	}

	public boolean referencesBadge(@Nullable Badge value) {
		return sameRow(badge, value, Badge::getId);
	}

	public void changeBadge(@Nullable Badge value) {
		validateBadge(value);
		if (sameRow(badge, value, Badge::getId)) {
			if (value != null) value.linkEarnedBadgesByBadge(this);
			return;
		}
		Badge previous = badge;
		badge = value;
		if (previous != null) previous.unlinkEarnedBadgesByBadge(this);
		if (value != null) value.linkEarnedBadgesByBadge(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
