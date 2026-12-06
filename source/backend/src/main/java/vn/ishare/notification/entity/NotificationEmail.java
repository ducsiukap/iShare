package vn.ishare.notification.entity;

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
import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.notification.enums.EmailEventType;
import vn.ishare.notification.enums.EmailStatus;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "notification_emails")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationEmail {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "event_type", nullable = false, length = 30)
	private EmailEventType eventType;

	@Column(name = "queued_at", nullable = false, columnDefinition = "timestamptz")
	private Instant queuedAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private EmailStatus status;

	@Column(name = "retry_count", nullable = false)
	private int retryCount;

	@Column(name = "appeal_link", nullable = true, columnDefinition = "text")
	private @Nullable String appealLink;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "recipient_id", nullable = false)
	private @Nullable User recipient;

	public NotificationEmail(
		EmailEventType eventType,
		Instant queuedAt,
		EmailStatus status,
		int retryCount,
		@Nullable String appealLink,
		User recipient) {
		Objects.requireNonNull(eventType, "Trường eventType không được trống");
		Objects.requireNonNull(queuedAt, "Trường queuedAt không được trống");
		Objects.requireNonNull(status, "Trường status không được trống");
		validateRecipient(recipient);
		this.eventType = eventType;
		this.queuedAt = queuedAt;
		this.status = status;
		this.retryCount = retryCount;
		this.appealLink = appealLink;
		changeRecipient(recipient);
	}

	private void validateRecipient(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ recipient không được trống");
		if (value != null) value.getNotificationEmailsByRecipient().size();
		if (recipient != null) recipient.getNotificationEmailsByRecipient().size();
	}

	public boolean referencesRecipient(@Nullable User value) {
		return sameRow(recipient, value, User::getId);
	}

	public void changeRecipient(@Nullable User value) {
		validateRecipient(value);
		if (sameRow(recipient, value, User::getId)) {
			if (value != null) value.linkNotificationEmailsByRecipient(this);
			return;
		}
		User previous = recipient;
		recipient = value;
		if (previous != null) previous.unlinkNotificationEmailsByRecipient(this);
		if (value != null) value.linkNotificationEmailsByRecipient(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
