package vn.ishare.post.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

@Entity
@Table(
	name = "post_rescan_tasks",
	uniqueConstraints = @UniqueConstraint(name = "uq_post_rescan_version", columnNames = {"post_id", "scan_version"})
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostRescanTask {

	public enum TaskStatus { PENDING, CLAIMED, COMPLETED, FAILED }

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private @Nullable Long id;

	@Column(name = "post_id", nullable = false)
	private long postId;

	@Column(name = "scan_version", nullable = false)
	private long scanVersion;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private TaskStatus status;

	@Column(name = "attempt_count", nullable = false)
	private int attemptCount;

	@Column(name = "claim_token", nullable = true, length = 64)
	private @Nullable String claimToken;

	@Column(name = "lease_until", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant leaseUntil;

	@Column(name = "next_attempt_at", nullable = false, columnDefinition = "timestamptz")
	private Instant nextAttemptAt;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz")
	private Instant createdAt;

	public PostRescanTask(long postId, long scanVersion, Instant now) {
		Objects.requireNonNull(now);
		this.postId = postId;
		this.scanVersion = scanVersion;
		this.status = TaskStatus.PENDING;
		this.attemptCount = 0;
		this.nextAttemptAt = now;
		this.createdAt = now;
	}

	public void claim(String claimToken, Instant leaseUntil) {
		this.status = TaskStatus.CLAIMED;
		this.attemptCount++;
		this.claimToken = claimToken;
		this.leaseUntil = leaseUntil;
	}

	public void complete() {
		this.status = TaskStatus.COMPLETED;
		this.claimToken = null;
		this.leaseUntil = null;
	}

	public void scheduleRetry(Instant nextAttemptAt) {
		this.status = TaskStatus.PENDING;
		this.claimToken = null;
		this.leaseUntil = null;
		this.nextAttemptAt = nextAttemptAt;
	}

	public void markFailed() {
		this.status = TaskStatus.FAILED;
		this.claimToken = null;
		this.leaseUntil = null;
	}
}
