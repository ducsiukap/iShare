package vn.ishare.post.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/** Immutable ledger of actual upvote transitions for weekly/monthly statistics reconciliation. */
@Entity
@Table(name = "upvote_changes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UpvoteChange {

	public enum TargetType { POST, COMMENT }

	public enum Operation { ADDED, WITHDRAWN }

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private @Nullable Long id;

	@Column(name = "change_id", nullable = false, unique = true, length = 36)
	private String changeId;

	@Enumerated(EnumType.STRING)
	@Column(name = "target_type", nullable = false, length = 16)
	private TargetType targetType;

	@Column(name = "target_id", nullable = false)
	private long targetId;

	@Column(name = "giver_id", nullable = true)
	private @Nullable Long giverId;

	@Column(name = "recipient_id", nullable = false)
	private long recipientId;

	@Enumerated(EnumType.STRING)
	@Column(name = "operation", nullable = false, length = 16)
	private Operation operation;

	@Column(name = "effective_at", nullable = false, columnDefinition = "timestamptz")
	private Instant effectiveAt;

	@Column(name = "applied_point_delta", nullable = false)
	private int appliedPointDelta;

	private UpvoteChange(
		TargetType targetType,
		long targetId,
		@Nullable Long giverId,
		long recipientId,
		Operation operation,
		Instant effectiveAt,
		int appliedPointDelta) {
		this.changeId = UUID.randomUUID().toString();
		this.targetType = Objects.requireNonNull(targetType);
		this.targetId = targetId;
		this.giverId = giverId;
		this.recipientId = recipientId;
		this.operation = Objects.requireNonNull(operation);
		this.effectiveAt = Objects.requireNonNull(effectiveAt);
		this.appliedPointDelta = appliedPointDelta;
	}

	public static UpvoteChange postAdded(long postId, long giverId, long recipientId, Instant now, int delta) {
		return new UpvoteChange(TargetType.POST, postId, giverId, recipientId, Operation.ADDED, now, delta);
	}

	public static UpvoteChange postWithdrawn(long postId, long giverId, long recipientId, Instant now, int delta) {
		return new UpvoteChange(TargetType.POST, postId, giverId, recipientId, Operation.WITHDRAWN, now, delta);
	}

	public static UpvoteChange commentAdded(long commentId, long giverId, long recipientId, Instant now, int delta) {
		return new UpvoteChange(TargetType.COMMENT, commentId, giverId, recipientId, Operation.ADDED, now, delta);
	}

	public static UpvoteChange commentWithdrawn(long commentId, long giverId, long recipientId, Instant now, int delta) {
		return new UpvoteChange(TargetType.COMMENT, commentId, giverId, recipientId, Operation.WITHDRAWN, now, delta);
	}
}
