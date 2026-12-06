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
import vn.ishare.administration.entity.Appeal;
import vn.ishare.administration.entity.Banner;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.common.entity.ConfigSwitch;
import vn.ishare.common.enums.AdminActionType;
import vn.ishare.group.entity.Group;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.topic.entity.Tag;
import vn.ishare.topic.entity.Topic;
import vn.ishare.user.entity.User;

/** Append-only audit record. References are one-way and never cascade to business data. */
@Entity
@Table(name = "admin_logs")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminLog {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "action_type", nullable = false, length = 30, updatable = false)
	private AdminActionType actionType;

	@Column(name = "reason", nullable = true, columnDefinition = "text", updatable = false)
	private @Nullable String reason;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz", updatable = false)
	private Instant createdAt;

	@Column(name = "is_by_system", nullable = false, updatable = false)
	private boolean bySystem;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "actor_id", nullable = true, updatable = false)
	private @Nullable User actor;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "target_user_id", nullable = true, updatable = false)
	private @Nullable User targetUser;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "config_switch_id", nullable = true, updatable = false)
	private @Nullable ConfigSwitch configSwitch;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "banner_id", nullable = true, updatable = false)
	private @Nullable Banner banner;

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
	@JoinColumn(name = "report_case_id", nullable = true, updatable = false)
	private @Nullable ReportCase reportCase;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "appeal_id", nullable = true, updatable = false)
	private @Nullable Appeal appeal;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "topic_id", nullable = true, updatable = false)
	private @Nullable Topic topic;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "tag_id", nullable = true, updatable = false)
	private @Nullable Tag tag;

	public AdminLog(AdminActionType actionType, @Nullable String reason, Instant createdAt, boolean bySystem,
		@Nullable User actor,
		@Nullable User targetUser,
		@Nullable ConfigSwitch configSwitch,
		@Nullable Banner banner,
		@Nullable Post post,
		@Nullable Comment comment,
		@Nullable Group group,
		@Nullable ReportCase reportCase,
		@Nullable Appeal appeal,
		@Nullable Topic topic,
		@Nullable Tag tag) {
		this.actionType = Objects.requireNonNull(actionType, "Loại thao tác nhật ký không được trống");
		this.createdAt = Objects.requireNonNull(createdAt, "Thời điểm nhật ký không được trống");
		if (bySystem != (actionType == AdminActionType.REVOKE_MOD_ON_BAN)) {
			throw new IllegalArgumentException("Cờ hệ thống không phù hợp với thao tác nhật ký");
		}
		this.reason = reason;
		this.bySystem = bySystem;
		this.actor = actor;
		this.targetUser = targetUser;
		this.configSwitch = configSwitch;
		this.banner = banner;
		this.post = post;
		this.comment = comment;
		this.group = group;
		this.reportCase = reportCase;
		this.appeal = appeal;
		this.topic = topic;
		this.tag = tag;
	}
}
