package vn.ishare.administration.entity;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.administration.entity.Appeal;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.enums.WarningLevel;
import vn.ishare.administration.enums.WarningStatus;
import vn.ishare.notification.entity.Notification;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "warnings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Warning {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "reason", nullable = false, columnDefinition = "text")
	private String reason;

	@Column(name = "issued_at", nullable = false, columnDefinition = "timestamptz")
	private Instant issuedAt;

	@Column(name = "is_issued_by_ai", nullable = false)
	private boolean isIssuedByAi;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private WarningStatus status;

	@Enumerated(EnumType.STRING)
	@Column(name = "level_after", nullable = false, length = 30)
	private WarningLevel levelAfter;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "report_case_id", nullable = true)
	private @Nullable ReportCase reportCase;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "warned_user_id", nullable = false)
	private @Nullable User warnedUser;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "issued_by_id", nullable = true)
	private @Nullable User issuedBy;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "post_id", nullable = true)
	private @Nullable Post post;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "comment_id", nullable = true)
	private @Nullable Comment comment;

	@OneToOne(mappedBy = "warning", fetch = FetchType.LAZY)
	private @Nullable Notification notificationByWarning;

	@OneToOne(mappedBy = "warning", fetch = FetchType.LAZY)
	private @Nullable Appeal appealByWarning;

	public Warning(
		String reason,
		Instant issuedAt,
		boolean isIssuedByAi,
		WarningStatus status,
		WarningLevel levelAfter,
		@Nullable ReportCase reportCase,
		User warnedUser,
		@Nullable User issuedBy,
		@Nullable Post post,
		@Nullable Comment comment) {
		Objects.requireNonNull(reason, "Trường reason không được trống");
		Objects.requireNonNull(issuedAt, "Trường issuedAt không được trống");
		Objects.requireNonNull(status, "Trường status không được trống");
		Objects.requireNonNull(levelAfter, "Trường levelAfter không được trống");
		validateReportCase(reportCase);
		validateWarnedUser(warnedUser);
		validateIssuedBy(issuedBy);
		validatePost(post);
		validateComment(comment);
		this.reason = reason;
		this.issuedAt = issuedAt;
		this.isIssuedByAi = isIssuedByAi;
		this.status = status;
		this.levelAfter = levelAfter;
		changeReportCase(reportCase);
		changeWarnedUser(warnedUser);
		changeIssuedBy(issuedBy);
		changePost(post);
		changeComment(comment);
	}

	/** A warning issued by a staff member inside a case; see {@code ReportCase.openOnUser} for why no helpers run. */
	public static Warning issue(String reason, Instant issuedAt, WarningLevel levelAfter, ReportCase reportCase, User warnedUser, User issuedBy) {
		Objects.requireNonNull(reason, "Trường reason không được trống");
		Objects.requireNonNull(issuedAt, "Trường issuedAt không được trống");
		Objects.requireNonNull(levelAfter, "Trường levelAfter không được trống");
		Objects.requireNonNull(reportCase, "Quan hệ reportCase không được trống");
		Objects.requireNonNull(warnedUser, "Quan hệ warnedUser không được trống");
		Objects.requireNonNull(issuedBy, "Quan hệ issuedBy không được trống");
		Warning value = new Warning();
		value.reason = reason;
		value.issuedAt = issuedAt;
		value.isIssuedByAi = false;
		value.status = WarningStatus.ACTIVE;
		value.levelAfter = levelAfter;
		value.reportCase = reportCase;
		value.warnedUser = warnedUser;
		value.issuedBy = issuedBy;
		return value;
	}

	private void validateReportCase(@Nullable ReportCase value) {
		if (value != null) value.getWarningsByReportCase().size();
		if (reportCase != null) reportCase.getWarningsByReportCase().size();
	}

	public static Warning issueByAi(String reason, Instant now, WarningLevel level, User author,
		@Nullable ReportCase reportCase, Post post, @Nullable Comment comment) {
		Warning value = new Warning();
		value.reason = Objects.requireNonNull(reason);
		value.issuedAt = Objects.requireNonNull(now);
		value.isIssuedByAi = true;
		value.status = WarningStatus.ACTIVE;
		value.levelAfter = Objects.requireNonNull(level);
		value.warnedUser = Objects.requireNonNull(author);
		value.reportCase = reportCase;
		if (comment == null) value.post = Objects.requireNonNull(post);
		else value.comment = comment;
		return value;
	}

	public boolean referencesReportCase(@Nullable ReportCase value) {
		return sameRow(reportCase, value, ReportCase::getId);
	}

	public void changeReportCase(@Nullable ReportCase value) {
		validateReportCase(value);
		if (sameRow(reportCase, value, ReportCase::getId)) {
			if (value != null) value.linkWarningsByReportCase(this);
			return;
		}
		ReportCase previous = reportCase;
		reportCase = value;
		if (previous != null) previous.unlinkWarningsByReportCase(this);
		if (value != null) value.linkWarningsByReportCase(this);
	}

	private void validateWarnedUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ warnedUser không được trống");
		if (value != null) value.getWarningsByWarnedUser().size();
		if (warnedUser != null) warnedUser.getWarningsByWarnedUser().size();
	}

	public boolean referencesWarnedUser(@Nullable User value) {
		return sameRow(warnedUser, value, User::getId);
	}

	public void changeWarnedUser(@Nullable User value) {
		validateWarnedUser(value);
		if (sameRow(warnedUser, value, User::getId)) {
			if (value != null) value.linkWarningsByWarnedUser(this);
			return;
		}
		User previous = warnedUser;
		warnedUser = value;
		if (previous != null) previous.unlinkWarningsByWarnedUser(this);
		if (value != null) value.linkWarningsByWarnedUser(this);
	}

	private void validateIssuedBy(@Nullable User value) {
		if (value != null) value.getWarningsByIssuedBy().size();
		if (issuedBy != null) issuedBy.getWarningsByIssuedBy().size();
	}

	public boolean referencesIssuedBy(@Nullable User value) {
		return sameRow(issuedBy, value, User::getId);
	}

	public void changeIssuedBy(@Nullable User value) {
		validateIssuedBy(value);
		if (sameRow(issuedBy, value, User::getId)) {
			if (value != null) value.linkWarningsByIssuedBy(this);
			return;
		}
		User previous = issuedBy;
		issuedBy = value;
		if (previous != null) previous.unlinkWarningsByIssuedBy(this);
		if (value != null) value.linkWarningsByIssuedBy(this);
	}

	private void validatePost(@Nullable Post value) {
		if (value != null) value.getWarningsByPost().size();
		if (post != null) post.getWarningsByPost().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkWarningsByPost(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkWarningsByPost(this);
		if (value != null) value.linkWarningsByPost(this);
	}

	private void validateComment(@Nullable Comment value) {
		if (value != null) value.getWarningsByComment().size();
		if (comment != null) comment.getWarningsByComment().size();
	}

	public boolean referencesComment(@Nullable Comment value) {
		return sameRow(comment, value, Comment::getId);
	}

	public void changeComment(@Nullable Comment value) {
		validateComment(value);
		if (sameRow(comment, value, Comment::getId)) {
			if (value != null) value.linkWarningsByComment(this);
			return;
		}
		Comment previous = comment;
		comment = value;
		if (previous != null) previous.unlinkWarningsByComment(this);
		if (value != null) value.linkWarningsByComment(this);
	}

	public void changeNotificationByWarning(@Nullable Notification value) {
		if (value != null) {
			value.changeWarning(this);
		} else if (notificationByWarning != null) {
			notificationByWarning.changeWarning(null);
		}
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkNotificationByWarning(Notification value) {
		Objects.requireNonNull(value);
		if (!value.referencesWarning(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationByWarning != null && !sameRow(notificationByWarning, value, Notification::getId))
			throw new IllegalStateException("Quan hệ notificationByWarning đã có đối tượng khác");
		notificationByWarning = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkNotificationByWarning(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesWarning(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationByWarning != null && sameRow(notificationByWarning, value, Notification::getId) && notificationByWarning.referencesWarning(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(notificationByWarning, value, Notification::getId)) notificationByWarning = null;
	}

	public void changeAppealByWarning(@Nullable Appeal value) {
		if (value != null) {
			value.changeWarning(this);
		} else if (appealByWarning != null) {
			appealByWarning.changeWarning(null);
		}
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkAppealByWarning(Appeal value) {
		Objects.requireNonNull(value);
		if (!value.referencesWarning(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealByWarning != null && !sameRow(appealByWarning, value, Appeal::getId))
			throw new IllegalStateException("Quan hệ appealByWarning đã có đối tượng khác");
		appealByWarning = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkAppealByWarning(Appeal value) {
		Objects.requireNonNull(value);
		if (value.referencesWarning(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealByWarning != null && sameRow(appealByWarning, value, Appeal::getId) && appealByWarning.referencesWarning(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(appealByWarning, value, Appeal::getId)) appealByWarning = null;
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
