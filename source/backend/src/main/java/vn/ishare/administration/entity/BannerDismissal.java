package vn.ishare.administration.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.administration.entity.Banner;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "banner_dismissals")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BannerDismissal {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "banner_id", nullable = false)
	private @Nullable Banner banner;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private @Nullable User user;

	public BannerDismissal(
		Banner banner,
		User user) {
		validateBanner(banner);
		validateUser(user);
		changeBanner(banner);
		changeUser(user);
	}

	private void validateBanner(@Nullable Banner value) {
		Objects.requireNonNull(value, "Quan hệ banner không được trống");
		if (value != null) value.getDismissals().size();
		if (banner != null) banner.getDismissals().size();
	}

	public boolean referencesBanner(@Nullable Banner value) {
		return sameRow(banner, value, Banner::getId);
	}

	public void changeBanner(@Nullable Banner value) {
		validateBanner(value);
		if (sameRow(banner, value, Banner::getId)) {
			if (value != null) value.linkDismissals(this);
			return;
		}
		Banner previous = banner;
		banner = value;
		if (previous != null) previous.unlinkDismissals(this);
		if (value != null) value.linkDismissals(this);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null) value.getBannerDismissalsByUser().size();
		if (user != null) user.getBannerDismissalsByUser().size();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null) value.linkBannerDismissalsByUser(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null) previous.unlinkBannerDismissalsByUser(this);
		if (value != null) value.linkBannerDismissalsByUser(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
