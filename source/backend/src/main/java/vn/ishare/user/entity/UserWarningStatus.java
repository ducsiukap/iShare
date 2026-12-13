package vn.ishare.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are
 * read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case
 * transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "user_warning_statuses")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserWarningStatus {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "warning_count", nullable = false)
	private int warningCount;

	@Column(name = "probation_ends_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant probationEndsAt;

	/**
	 * Canonical temporary-ban deadline copied by Administration in its business
	 * transaction.
	 */
	@Column(name = "ban_ends_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant banEndsAt;

	/** Count and probation end after a warning or a probation step-down (BR-M08-29, BR-M08-30). */
	public void apply(int count, @Nullable Instant probationEnds) {
		if (count < 0) throw new IllegalArgumentException("Số lần cảnh cáo không được âm");
		this.warningCount = count;
		this.probationEndsAt = probationEnds;
	}

	public void changeBanDeadline(@Nullable Instant value) {
		this.banEndsAt = value;
	}

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	private @Nullable User user;

	public UserWarningStatus(
			int warningCount,
			@Nullable Instant probationEndsAt,
			User user) {
		validateUser(user);
		this.warningCount = warningCount;
		this.probationEndsAt = probationEndsAt;
		changeUser(user);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null && value.getUserWarningStatusByUser() != null
				&& !sameRow(value.getUserWarningStatusByUser(), this, UserWarningStatus::getId))
			throw new IllegalStateException("Quan hệ userWarningStatusByUser đã có đối tượng khác");
		if (user != null)
			user.getUserWarningStatusByUser();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null)
				value.linkUserWarningStatusByUser(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null)
			previous.unlinkUserWarningStatusByUser(this);
		if (value != null)
			value.linkUserWarningStatusByUser(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
			Function<T, @Nullable Long> identifier) {
		if (first == second)
			return true;
		if (first == null || second == null)
			return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
