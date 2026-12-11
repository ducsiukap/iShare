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
 * Relationship changes use the owning-side helpers; inverse collections are
 * read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case
 * transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "login_sessions", indexes = @jakarta.persistence.Index(name = "ix_login_sessions_user", columnList = "user_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LoginSession {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "device", nullable = false, columnDefinition = "text")
	private String device;

	@Column(name = "access_expires_at", nullable = false, columnDefinition = "timestamptz")
	private Instant accessExpiresAt;

	@Column(name = "refresh_token", nullable = false, unique = true, columnDefinition = "text")
	private String refreshToken;

	@Column(name = "refresh_expires_at", nullable = false, columnDefinition = "timestamptz")
	private Instant refreshExpiresAt;

	public void rotateRefresh(String hash, Instant accessEnd, Instant refreshEnd) {
		if (hash == null || !hash.matches("[a-f0-9]{64}") || accessEnd == null || refreshEnd == null
				|| !refreshEnd.isAfter(accessEnd))
			throw new IllegalArgumentException("Invalid session rotation");
		refreshToken = hash;
		accessExpiresAt = accessEnd;
		refreshExpiresAt = refreshEnd;
	}

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private @Nullable User user;

	public LoginSession(
			String device,
			Instant accessExpiresAt,
			String refreshToken,
			Instant refreshExpiresAt,
			User user) {
		Objects.requireNonNull(device, "Trường device không được trống");
		Objects.requireNonNull(accessExpiresAt, "Trường accessExpiresAt không được trống");
		Objects.requireNonNull(refreshToken, "Trường refreshToken không được trống");
		Objects.requireNonNull(refreshExpiresAt, "Trường refreshExpiresAt không được trống");
		validateUser(user);
		this.device = device;
		this.accessExpiresAt = accessExpiresAt;
		this.refreshToken = refreshToken;
		this.refreshExpiresAt = refreshExpiresAt;
		changeUser(user);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null)
			value.getLoginSessions().size();
		if (user != null)
			user.getLoginSessions().size();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null)
				value.linkLoginSessions(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null)
			previous.unlinkLoginSessions(this);
		if (value != null)
			value.linkLoginSessions(this);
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
