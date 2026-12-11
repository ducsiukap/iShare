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
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

@Entity
@Table(
	name = "embedding_tasks",
	uniqueConstraints = @UniqueConstraint(name = "uq_embedding_post_version", columnNames = {"post_id", "text_version"})
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EmbeddingTask {

	public enum TaskStatus { INITIAL, BACKFILL, COMPLETED }

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private @Nullable Long id;

	@Column(name = "post_id", nullable = false)
	private long postId;

	@Column(name = "text_version", nullable = false)
	private long textVersion;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private TaskStatus status;

	@Column(name = "cycle_id", nullable = false, length = 36)
	private String cycleId;

	@Column(name = "claim_token", nullable = true, length = 36)
	private @Nullable String claimToken;

	@Column(name = "lease_until", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant leaseUntil;

	@Column(name = "attempt_count", nullable = false)
	private int attemptCount;

	@Column(name = "next_attempt_at", nullable = false, columnDefinition = "timestamptz")
	private Instant nextAttemptAt;

	@Column(name = "result_receipt", nullable = true, columnDefinition = "text")
	private @Nullable String resultReceipt;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz")
	private Instant createdAt;

	public EmbeddingTask(long postId, long textVersion, UUID cycleId, Instant now) {
		Objects.requireNonNull(cycleId);
		Objects.requireNonNull(now);
		this.postId = postId;
		this.textVersion = textVersion;
		this.status = TaskStatus.INITIAL;
		this.cycleId = cycleId.toString();
		this.attemptCount = 0;
		this.nextAttemptAt = now;
		this.createdAt = now;
	}
}
