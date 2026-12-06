package vn.ishare.administration.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import vn.ishare.administration.entity.BannerDismissal;
import vn.ishare.administration.enums.BannerStatus;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "banners")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Banner {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "content", nullable = false, length = 200)
	private String content;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private BannerStatus status;

	@OneToMany(mappedBy = "banner", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<BannerDismissal> dismissals = new ArrayList<>();

	public Banner(
		String content,
		BannerStatus status) {
		Objects.requireNonNull(content, "Trường content không được trống");
		Objects.requireNonNull(status, "Trường status không được trống");
		this.content = content;
		this.status = status;
	}

	public List<BannerDismissal> getDismissals() {
		return Collections.unmodifiableList(dismissals);
	}

	public void addToDismissals(BannerDismissal value) {
		Objects.requireNonNull(value).changeBanner(this);
	}

	public void removeFromDismissals(BannerDismissal value) {
		Objects.requireNonNull(value);
		if (value.referencesBanner(this)) value.changeBanner(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkDismissals(BannerDismissal value) {
		Objects.requireNonNull(value);
		if (!value.referencesBanner(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (dismissals.stream().noneMatch(item -> sameRow(item, value, BannerDismissal::getId))) dismissals.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkDismissals(BannerDismissal value) {
		Objects.requireNonNull(value);
		if (value.referencesBanner(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (dismissals.stream().anyMatch(item -> sameRow(item, value, BannerDismissal::getId) && item.referencesBanner(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		dismissals.removeIf(item -> sameRow(item, value, BannerDismissal::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
