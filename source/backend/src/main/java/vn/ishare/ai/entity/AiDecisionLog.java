package vn.ishare.ai.entity;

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
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Check;
import org.jspecify.annotations.Nullable;
import vn.ishare.ai.enums.AiCallType;
import vn.ishare.ai.enums.ScoreBand;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(
	name = "ai_decision_logs",
	indexes = {
		@Index(name = "ux_ai_decision_logs_logical_call_id", columnList = "logical_call_id", unique = true),
		@Index(name = "ix_ai_decision_logs_post_created", columnList = "post_id, created_at, id"),
		@Index(name = "ix_ai_decision_logs_comment_created", columnList = "comment_id, created_at, id")
	}
)
@Check(constraints = "(post_id IS NULL) <> (comment_id IS NULL)")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiDecisionLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "logical_call_id", nullable = true)
	private @Nullable UUID logicalCallId;

	@Enumerated(EnumType.STRING)
	@Column(name = "call_type", nullable = false, length = 30)
	private AiCallType callType;

	@Column(name = "is_success", nullable = false)
	private boolean isSuccess;

	@Column(name = "raw_output", nullable = true, columnDefinition = "text")
	private @Nullable String rawOutput;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz")
	private Instant createdAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "score_band", nullable = true, length = 30)
	private @Nullable ScoreBand scoreBand;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "post_id", nullable = true)
	private @Nullable Post post;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "comment_id", nullable = true)
	private @Nullable Comment comment;

	public AiDecisionLog(
		AiCallType callType,
		boolean isSuccess,
		@Nullable String rawOutput,
		Instant createdAt,
		@Nullable ScoreBand scoreBand,
		@Nullable Post post,
		@Nullable Comment comment) {
		Objects.requireNonNull(callType, "Trường callType không được trống");
		Objects.requireNonNull(createdAt, "Trường createdAt không được trống");
		validatePost(post);
		validateComment(comment);
		this.callType = callType;
		this.isSuccess = isSuccess;
		this.rawOutput = rawOutput;
		this.createdAt = createdAt;
		this.scoreBand = scoreBand;
		changePost(post);
		changeComment(comment);
	}

	/**
	 * Safe factory for AI decision logging: attaches FK references without hydrating
	 * inverse collections on hot Post/Comment parents.
	 */
	public static AiDecisionLog create(
		UUID logicalCallId,
		AiCallType callType,
		boolean isSuccess,
		@Nullable String rawOutput,
		Instant createdAt,
		@Nullable ScoreBand scoreBand,
		@Nullable Post postRef,
		@Nullable Comment commentRef) {
		Objects.requireNonNull(logicalCallId, "Trường logicalCallId không được trống");
		Objects.requireNonNull(callType, "Trường callType không được trống");
		Objects.requireNonNull(createdAt, "Trường createdAt không được trống");
		if ((postRef == null) == (commentRef == null)) {
			throw new IllegalArgumentException("AiDecisionLog requires exactly one of post or comment");
		}
		AiDecisionLog log = new AiDecisionLog();
		log.logicalCallId = logicalCallId;
		log.callType = callType;
		log.isSuccess = isSuccess;
		log.rawOutput = rawOutput;
		log.createdAt = createdAt;
		log.scoreBand = scoreBand;
		log.post = postRef;
		log.comment = commentRef;
		return log;
	}

	private void validatePost(@Nullable Post value) {
		if (value != null) value.getAiDecisionLogsByPost().size();
		if (post != null) post.getAiDecisionLogsByPost().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkAiDecisionLogsByPost(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkAiDecisionLogsByPost(this);
		if (value != null) value.linkAiDecisionLogsByPost(this);
	}

	private void validateComment(@Nullable Comment value) {
		if (value != null) value.getAiDecisionLogsByComment().size();
		if (comment != null) comment.getAiDecisionLogsByComment().size();
	}

	public boolean referencesComment(@Nullable Comment value) {
		return sameRow(comment, value, Comment::getId);
	}

	public void changeComment(@Nullable Comment value) {
		validateComment(value);
		if (sameRow(comment, value, Comment::getId)) {
			if (value != null) value.linkAiDecisionLogsByComment(this);
			return;
		}
		Comment previous = comment;
		comment = value;
		if (previous != null) previous.unlinkAiDecisionLogsByComment(this);
		if (value != null) value.linkAiDecisionLogsByComment(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
