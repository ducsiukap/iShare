package vn.ishare.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Index;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.MagicLinkPurpose;

/**
 * Relationship changes use the owning-side helpers; inverse collections are
 * read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case
 * transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "magic_links", indexes = @Index(name = "ix_magic_link_latest", columnList = "user_id,purpose,sent_at,id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MagicLink {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "purpose", nullable = false, length = 30)
	private MagicLinkPurpose purpose;

	@Column(name = "token", nullable = false, unique = true, columnDefinition = "text")
	private String token;

	@Column(name = "sent_at", nullable = false, columnDefinition = "timestamptz")
	private Instant sentAt;

	@Column(name = "is_used", nullable = false)
	private boolean isUsed;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private @Nullable User user;

	public MagicLink(
			MagicLinkPurpose purpose,
			String token,
			Instant sentAt,
			boolean isUsed,
			User user) {
		Objects.requireNonNull(purpose, "Trường purpose không được trống");
		Objects.requireNonNull(token, "Trường token không được trống");
		Objects.requireNonNull(sentAt, "Trường sentAt không được trống");
		validateUser(user);
		this.purpose = purpose;
		this.token = token;
		this.sentAt = sentAt;
		this.isUsed = isUsed;
		changeUser(user);
	}

	public void markUsed() {
		if (isUsed)
			throw new IllegalStateException("Liên kết đã được sử dụng");
		isUsed = true;
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null)
			value.getMagicLinks().size();
		if (user != null)
			user.getMagicLinks().size();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null)
				value.linkMagicLinks(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null)
			previous.unlinkMagicLinks(this);
		if (value != null)
			value.linkMagicLinks(this);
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
