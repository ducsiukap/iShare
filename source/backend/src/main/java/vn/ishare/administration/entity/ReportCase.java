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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.administration.entity.Appeal;
import vn.ishare.administration.entity.Ban;
import vn.ishare.administration.entity.Report;
import vn.ishare.administration.entity.Warning;
import vn.ishare.administration.enums.ReportConclusion;
import vn.ishare.administration.enums.ReportStatus;
import vn.ishare.administration.enums.ReportTargetType;
import vn.ishare.group.entity.Group;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "report_cases")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReportCase {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "target_type", nullable = false, length = 30)
	private ReportTargetType targetType;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private ReportStatus status;

	@Column(name = "opened_at", nullable = false, columnDefinition = "timestamptz")
	private Instant openedAt;

	@Column(name = "is_ban_request", nullable = false)
	private boolean isBanRequest;

	@Column(name = "last_holder_action_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant lastHolderActionAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "conclusion", nullable = true, length = 30)
	private @Nullable ReportConclusion conclusion;

	@Column(name = "conclusion_reason", nullable = true, columnDefinition = "text")
	private @Nullable String conclusionReason;

	@Column(name = "concluded_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant concludedAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "post_id", nullable = true)
	private @Nullable Post post;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "comment_id", nullable = true)
	private @Nullable Comment comment;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "reported_user_id", nullable = true)
	private @Nullable User reportedUser;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "group_id", nullable = true)
	private @Nullable Group group;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "holder_id", nullable = true)
	private @Nullable User holder;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "concluded_by_id", nullable = true)
	private @Nullable User concludedBy;

	@OneToMany(mappedBy = "reportCase", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Report> reports = new ArrayList<>();

	@OneToMany(mappedBy = "reportCase", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Warning> warningsByReportCase = new ArrayList<>();

	@OneToMany(mappedBy = "reportCase", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Ban> bansByReportCase = new ArrayList<>();

	@OneToOne(mappedBy = "reportCase", fetch = FetchType.LAZY)
	private @Nullable Appeal appealByReportCase;

	public ReportCase(
		ReportTargetType targetType,
		ReportStatus status,
		Instant openedAt,
		boolean isBanRequest,
		@Nullable Instant lastHolderActionAt,
		@Nullable ReportConclusion conclusion,
		@Nullable String conclusionReason,
		@Nullable Instant concludedAt,
		@Nullable Post post,
		@Nullable Comment comment,
		@Nullable User reportedUser,
		@Nullable Group group,
		@Nullable User holder,
		@Nullable User concludedBy) {
		Objects.requireNonNull(targetType, "Trường targetType không được trống");
		Objects.requireNonNull(status, "Trường status không được trống");
		Objects.requireNonNull(openedAt, "Trường openedAt không được trống");
		validatePost(post);
		validateComment(comment);
		validateReportedUser(reportedUser);
		validateGroup(group);
		validateHolder(holder);
		validateConcludedBy(concludedBy);
		this.targetType = targetType;
		this.status = status;
		this.openedAt = openedAt;
		this.isBanRequest = isBanRequest;
		this.lastHolderActionAt = lastHolderActionAt;
		this.conclusion = conclusion;
		this.conclusionReason = conclusionReason;
		this.concludedAt = concludedAt;
		changePost(post);
		changeComment(comment);
		changeReportedUser(reportedUser);
		changeGroup(group);
		changeHolder(holder);
		changeConcludedBy(concludedBy);
	}

	private void validatePost(@Nullable Post value) {
		if (value != null) value.getReportCasesByPost().size();
		if (post != null) post.getReportCasesByPost().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkReportCasesByPost(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkReportCasesByPost(this);
		if (value != null) value.linkReportCasesByPost(this);
	}

	private void validateComment(@Nullable Comment value) {
		if (value != null) value.getReportCasesByComment().size();
		if (comment != null) comment.getReportCasesByComment().size();
	}

	public boolean referencesComment(@Nullable Comment value) {
		return sameRow(comment, value, Comment::getId);
	}

	public void changeComment(@Nullable Comment value) {
		validateComment(value);
		if (sameRow(comment, value, Comment::getId)) {
			if (value != null) value.linkReportCasesByComment(this);
			return;
		}
		Comment previous = comment;
		comment = value;
		if (previous != null) previous.unlinkReportCasesByComment(this);
		if (value != null) value.linkReportCasesByComment(this);
	}

	private void validateReportedUser(@Nullable User value) {
		if (value != null) value.getReportCasesByReportedUser().size();
		if (reportedUser != null) reportedUser.getReportCasesByReportedUser().size();
	}

	public boolean referencesReportedUser(@Nullable User value) {
		return sameRow(reportedUser, value, User::getId);
	}

	public void changeReportedUser(@Nullable User value) {
		validateReportedUser(value);
		if (sameRow(reportedUser, value, User::getId)) {
			if (value != null) value.linkReportCasesByReportedUser(this);
			return;
		}
		User previous = reportedUser;
		reportedUser = value;
		if (previous != null) previous.unlinkReportCasesByReportedUser(this);
		if (value != null) value.linkReportCasesByReportedUser(this);
	}

	private void validateGroup(@Nullable Group value) {
		if (value != null) value.getReportCasesByGroup().size();
		if (group != null) group.getReportCasesByGroup().size();
	}

	public boolean referencesGroup(@Nullable Group value) {
		return sameRow(group, value, Group::getId);
	}

	public void changeGroup(@Nullable Group value) {
		validateGroup(value);
		if (sameRow(group, value, Group::getId)) {
			if (value != null) value.linkReportCasesByGroup(this);
			return;
		}
		Group previous = group;
		group = value;
		if (previous != null) previous.unlinkReportCasesByGroup(this);
		if (value != null) value.linkReportCasesByGroup(this);
	}

	private void validateHolder(@Nullable User value) {
		if (value != null) value.getReportCasesByHolder().size();
		if (holder != null) holder.getReportCasesByHolder().size();
	}

	public boolean referencesHolder(@Nullable User value) {
		return sameRow(holder, value, User::getId);
	}

	public void changeHolder(@Nullable User value) {
		validateHolder(value);
		if (sameRow(holder, value, User::getId)) {
			if (value != null) value.linkReportCasesByHolder(this);
			return;
		}
		User previous = holder;
		holder = value;
		if (previous != null) previous.unlinkReportCasesByHolder(this);
		if (value != null) value.linkReportCasesByHolder(this);
	}

	private void validateConcludedBy(@Nullable User value) {
		if (value != null) value.getReportCasesByConcludedBy().size();
		if (concludedBy != null) concludedBy.getReportCasesByConcludedBy().size();
	}

	public boolean referencesConcludedBy(@Nullable User value) {
		return sameRow(concludedBy, value, User::getId);
	}

	public void changeConcludedBy(@Nullable User value) {
		validateConcludedBy(value);
		if (sameRow(concludedBy, value, User::getId)) {
			if (value != null) value.linkReportCasesByConcludedBy(this);
			return;
		}
		User previous = concludedBy;
		concludedBy = value;
		if (previous != null) previous.unlinkReportCasesByConcludedBy(this);
		if (value != null) value.linkReportCasesByConcludedBy(this);
	}

	public List<Report> getReports() {
		return Collections.unmodifiableList(reports);
	}

	public void addToReports(Report value) {
		Objects.requireNonNull(value).changeReportCase(this);
	}

	public void removeFromReports(Report value) {
		Objects.requireNonNull(value);
		if (value.referencesReportCase(this)) value.changeReportCase(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkReports(Report value) {
		Objects.requireNonNull(value);
		if (!value.referencesReportCase(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reports.stream().noneMatch(item -> sameRow(item, value, Report::getId))) reports.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkReports(Report value) {
		Objects.requireNonNull(value);
		if (value.referencesReportCase(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reports.stream().anyMatch(item -> sameRow(item, value, Report::getId) && item.referencesReportCase(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		reports.removeIf(item -> sameRow(item, value, Report::getId));
	}

	public List<Warning> getWarningsByReportCase() {
		return Collections.unmodifiableList(warningsByReportCase);
	}

	public void addToWarningsByReportCase(Warning value) {
		Objects.requireNonNull(value).changeReportCase(this);
	}

	public void removeFromWarningsByReportCase(Warning value) {
		Objects.requireNonNull(value);
		if (value.referencesReportCase(this)) value.changeReportCase(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkWarningsByReportCase(Warning value) {
		Objects.requireNonNull(value);
		if (!value.referencesReportCase(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (warningsByReportCase.stream().noneMatch(item -> sameRow(item, value, Warning::getId))) warningsByReportCase.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkWarningsByReportCase(Warning value) {
		Objects.requireNonNull(value);
		if (value.referencesReportCase(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (warningsByReportCase.stream().anyMatch(item -> sameRow(item, value, Warning::getId) && item.referencesReportCase(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		warningsByReportCase.removeIf(item -> sameRow(item, value, Warning::getId));
	}

	public List<Ban> getBansByReportCase() {
		return Collections.unmodifiableList(bansByReportCase);
	}

	public void addToBansByReportCase(Ban value) {
		Objects.requireNonNull(value).changeReportCase(this);
	}

	public void removeFromBansByReportCase(Ban value) {
		Objects.requireNonNull(value);
		if (value.referencesReportCase(this)) value.changeReportCase(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkBansByReportCase(Ban value) {
		Objects.requireNonNull(value);
		if (!value.referencesReportCase(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (bansByReportCase.stream().noneMatch(item -> sameRow(item, value, Ban::getId))) bansByReportCase.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkBansByReportCase(Ban value) {
		Objects.requireNonNull(value);
		if (value.referencesReportCase(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (bansByReportCase.stream().anyMatch(item -> sameRow(item, value, Ban::getId) && item.referencesReportCase(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		bansByReportCase.removeIf(item -> sameRow(item, value, Ban::getId));
	}

	public void changeAppealByReportCase(@Nullable Appeal value) {
		if (value != null) {
			value.changeReportCase(this);
		} else if (appealByReportCase != null) {
			appealByReportCase.changeReportCase(null);
		}
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkAppealByReportCase(Appeal value) {
		Objects.requireNonNull(value);
		if (!value.referencesReportCase(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealByReportCase != null && !sameRow(appealByReportCase, value, Appeal::getId))
			throw new IllegalStateException("Quan hệ appealByReportCase đã có đối tượng khác");
		appealByReportCase = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkAppealByReportCase(Appeal value) {
		Objects.requireNonNull(value);
		if (value.referencesReportCase(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealByReportCase != null && sameRow(appealByReportCase, value, Appeal::getId) && appealByReportCase.referencesReportCase(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(appealByReportCase, value, Appeal::getId)) appealByReportCase = null;
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
