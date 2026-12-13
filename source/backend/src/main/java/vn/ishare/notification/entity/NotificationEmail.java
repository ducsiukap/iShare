package vn.ishare.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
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
@Table(
	name = "notification_emails",
	indexes = @Index(
		name = "ix_notification_emails_pending_due",
		columnList = "status, next_attempt_at, id"
	)
)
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
 @Column(name="attempts_started",nullable=false,columnDefinition="integer default 0")
 private int attemptsStarted;
 @Column(name="last_attempt_at",columnDefinition="timestamptz")
 private @Nullable Instant lastAttemptAt;
 public int effectiveAttempts(){return Math.max(attemptsStarted,retryCount>0?retryCount+1:0);}
 public boolean due(Instant now){return status==EmailStatus.PENDING && (lastAttemptAt==null || !now.isBefore(lastAttemptAt.plusSeconds(60)));}
 public void startAttempt(Instant now){attemptsStarted=effectiveAttempts()+1;retryCount=Math.max(0,attemptsStarted-1);lastAttemptAt=now;}
 public void finishAttempt(boolean sent,boolean permanent){status=sent?EmailStatus.SENT:(permanent || effectiveAttempts()>=4?EmailStatus.STOPPED:EmailStatus.PENDING);}

 @Column(name="lifecycle_cycle",columnDefinition="timestamptz") private @Nullable Instant lifecycleCycle;
 @Column(name="claim_token") private @Nullable UUID claimToken;
 @Column(name="lease_until",columnDefinition="timestamptz") private @Nullable Instant leaseUntil;
 @Column(name="next_attempt_at",columnDefinition="timestamptz") private @Nullable Instant nextAttemptAt;

 public void bindLifecycleCycle(Instant cycle){if(eventType!=EmailEventType.DELETION_WARNING)throw new IllegalStateException("Not a lifecycle email");lifecycleCycle=Objects.requireNonNull(cycle);}

 /** Creates a NotificationEmail without hydrating inverse collections. */
 public static NotificationEmail create(
	EmailEventType eventType,
	Instant queuedAt,
	EmailStatus status,
	int retryCount,
	@Nullable String appealLink,
	User recipient) {
	NotificationEmail entity = new NotificationEmail();
	entity.eventType = Objects.requireNonNull(eventType, "Trường eventType không được trống");
	entity.queuedAt = Objects.requireNonNull(queuedAt, "Trường queuedAt không được trống");
	entity.status = Objects.requireNonNull(status, "Trường status không được trống");
	entity.retryCount = retryCount;
	entity.appealLink = appealLink;
	entity.recipient = Objects.requireNonNull(recipient, "Quan hệ recipient không được trống");
	entity.nextAttemptAt = queuedAt;
	return entity;
 }

 /** Reserves a dispatch attempt with a fencing claimToken and lease deadline. */
 public void reserveAttempt(UUID token, Instant now, Instant leaseUntil) {
	if (this.status != EmailStatus.PENDING) {
		throw new IllegalStateException("Only PENDING emails can be reserved");
	}
	this.claimToken = Objects.requireNonNull(token);
	this.leaseUntil = Objects.requireNonNull(leaseUntil);
	startAttempt(Objects.requireNonNull(now));
 }

 /** Completes a reserved attempt if claimToken matches and row is still PENDING. */
 public boolean finish(UUID token, boolean sent, boolean permanent, Instant nextAttemptAt) {
	Objects.requireNonNull(token);
	if (this.claimToken == null || !this.claimToken.equals(token)) {
		throw new IllegalStateException("Stale or mismatched email claimToken");
	}
	if (this.status != EmailStatus.PENDING) {
		return false;
	}
	this.claimToken = null;
	this.leaseUntil = null;
	finishAttempt(sent, permanent);
	this.nextAttemptAt = this.status == EmailStatus.PENDING ? Objects.requireNonNull(nextAttemptAt) : null;
	return true;
 }
}
