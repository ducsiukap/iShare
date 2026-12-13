package vn.ishare.common.entity;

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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import org.jspecify.annotations.Nullable;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.common.enums.ModerationActionType;
import vn.ishare.group.entity.Group;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.topic.entity.Tag;
import vn.ishare.user.entity.User;

/** Append-only audit record. References are one-way and never cascade to business data. */
@Entity
@Table(name = "moderation_logs")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ModerationLog {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "action_type", nullable = false, length = 30, updatable = false)
	private ModerationActionType actionType;

	@Column(name = "reason", nullable = false, columnDefinition = "text", updatable = false)
	private String reason;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz", updatable = false)
	private Instant createdAt;

	@Column(name = "is_by_ai", nullable = false, updatable = false)
	private boolean byAi;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "actor_id", nullable = true, updatable = false)
	private @Nullable User actor;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "target_user_id", nullable = true, updatable = false)
	private @Nullable User targetUser;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "post_id", nullable = true, updatable = false)
	private @Nullable Post post;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "comment_id", nullable = true, updatable = false)
	private @Nullable Comment comment;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "group_id", nullable = true, updatable = false)
	private @Nullable Group group;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "tag_id", nullable = true, updatable = false)
	private @Nullable Tag tag;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "report_case_id", nullable = true, updatable = false)
	private @Nullable ReportCase reportCase;

	public ModerationLog(ModerationActionType actionType, String reason, Instant createdAt, boolean byAi,
		@Nullable User actor,
		@Nullable User targetUser,
		@Nullable Post post,
		@Nullable Comment comment,
		@Nullable Group group,
		@Nullable Tag tag,
		@Nullable ReportCase reportCase) {
		this.actionType = Objects.requireNonNull(actionType, "Loại thao tác nhật ký không được trống");
		this.createdAt = Objects.requireNonNull(createdAt, "Thời điểm nhật ký không được trống");
		if (reason == null || (!actionType.allowsBlankReason() && reason.isBlank())) {
			throw new IllegalArgumentException("Nhật ký kiểm duyệt phải có lý do");
		}
		this.reason = reason;
		this.byAi = byAi;
		this.actor = actor;
		this.targetUser = targetUser;
		this.post = post;
		this.comment = comment;
		this.group = group;
		this.tag = tag;
		this.reportCase = reportCase;
	}
}
