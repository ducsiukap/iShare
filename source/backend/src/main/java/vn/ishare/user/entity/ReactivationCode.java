package vn.ishare.user.entity;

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
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "reactivation_codes", indexes = @jakarta.persistence.Index(name="ix_reactivation_code_latest", columnList="user_id,sent_at,id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReactivationCode {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "code", nullable = false, length = 6)
	private String code;

	@Column(name = "sent_at", nullable = false, columnDefinition = "timestamptz")
	private Instant sentAt;

	@Column(name = "failed_attempt_count", nullable = false)
	private int failedAttemptCount;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private @Nullable User user;

	public ReactivationCode(
		String code,
		Instant sentAt,
		int failedAttemptCount,
		User user) {
		Objects.requireNonNull(code, "Trường code không được trống");
		Objects.requireNonNull(sentAt, "Trường sentAt không được trống");
		validateUser(user);
		this.code = code;
		this.sentAt = sentAt;
		this.failedAttemptCount = failedAttemptCount;
		changeUser(user);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null) value.getReactivationCodes().size();
		if (user != null) user.getReactivationCodes().size();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null) value.linkReactivationCodes(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null) previous.unlinkReactivationCodes(this);
		if (value != null) value.linkReactivationCodes(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
 public void recordFailure(){failedAttemptCount=Math.min(5,failedAttemptCount+1);}

}
