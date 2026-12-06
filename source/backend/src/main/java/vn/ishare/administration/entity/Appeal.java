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
import vn.ishare.administration.entity.AppealEvidence;
import vn.ishare.administration.entity.Ban;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.entity.Warning;
import vn.ishare.administration.enums.AppealConclusion;
import vn.ishare.administration.enums.AppealStatus;
import vn.ishare.administration.enums.AppealType;
import vn.ishare.notification.entity.Notification;
import vn.ishare.post.entity.Post;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.UserRole;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "appeals")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Appeal {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "type", nullable = false, length = 30)
	private AppealType type;

	@Column(name = "explanation", nullable = false, columnDefinition = "text")
	private String explanation;

	@Column(name = "submitted_at", nullable = false, columnDefinition = "timestamptz")
	private Instant submittedAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private AppealStatus status;

	@Column(name = "last_holder_action_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant lastHolderActionAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "conclusion", nullable = true, length = 30)
	private @Nullable AppealConclusion conclusion;

	@Column(name = "conclusion_reason", nullable = true, columnDefinition = "text")
	private @Nullable String conclusionReason;

	@Column(name = "concluded_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant concludedAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "role_at_action", nullable = false, length = 30)
	private UserRole roleAtAction;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "appellant_id", nullable = false)
	private @Nullable User appellant;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "holder_id", nullable = true)
	private @Nullable User holder;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "concluded_by_id", nullable = true)
	private @Nullable User concludedBy;

	@OneToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "warning_id", nullable = true, unique = true)
	private @Nullable Warning warning;

	@OneToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "ban_id", nullable = true, unique = true)
	private @Nullable Ban ban;

	@OneToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "report_case_id", nullable = true, unique = true)
	private @Nullable ReportCase reportCase;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "post_id", nullable = true)
	private @Nullable Post post;

	@OneToOne(mappedBy = "appeal", fetch = FetchType.LAZY)
	private @Nullable Notification notificationByAppeal;

	@OneToMany(mappedBy = "appeal", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<AppealEvidence> evidences = new ArrayList<>();

	public Appeal(
		AppealType type,
		String explanation,
		Instant submittedAt,
		AppealStatus status,
		@Nullable Instant lastHolderActionAt,
		@Nullable AppealConclusion conclusion,
		@Nullable String conclusionReason,
		@Nullable Instant concludedAt,
		UserRole roleAtAction,
		User appellant,
		@Nullable User holder,
		@Nullable User concludedBy,
		@Nullable Warning warning,
		@Nullable Ban ban,
		@Nullable ReportCase reportCase,
		@Nullable Post post) {
		Objects.requireNonNull(type, "Trường type không được trống");
		Objects.requireNonNull(explanation, "Trường explanation không được trống");
		Objects.requireNonNull(submittedAt, "Trường submittedAt không được trống");
		Objects.requireNonNull(status, "Trường status không được trống");
		Objects.requireNonNull(roleAtAction, "Trường roleAtAction không được trống");
		validateAppellant(appellant);
		validateHolder(holder);
		validateConcludedBy(concludedBy);
		validateWarning(warning);
		validateBan(ban);
		validateReportCase(reportCase);
		validatePost(post);
		this.type = type;
		this.explanation = explanation;
		this.submittedAt = submittedAt;
		this.status = status;
		this.lastHolderActionAt = lastHolderActionAt;
		this.conclusion = conclusion;
		this.conclusionReason = conclusionReason;
		this.concludedAt = concludedAt;
		this.roleAtAction = roleAtAction;
		changeAppellant(appellant);
		changeHolder(holder);
		changeConcludedBy(concludedBy);
		changeWarning(warning);
		changeBan(ban);
		changeReportCase(reportCase);
		changePost(post);
	}

	private void validateAppellant(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ appellant không được trống");
		if (value != null) value.getAppealsByAppellant().size();
		if (appellant != null) appellant.getAppealsByAppellant().size();
	}

	public boolean referencesAppellant(@Nullable User value) {
		return sameRow(appellant, value, User::getId);
	}

	public void changeAppellant(@Nullable User value) {
		validateAppellant(value);
		if (sameRow(appellant, value, User::getId)) {
			if (value != null) value.linkAppealsByAppellant(this);
			return;
		}
		User previous = appellant;
		appellant = value;
		if (previous != null) previous.unlinkAppealsByAppellant(this);
		if (value != null) value.linkAppealsByAppellant(this);
	}

	private void validateHolder(@Nullable User value) {
		if (value != null) value.getAppealsByHolder().size();
		if (holder != null) holder.getAppealsByHolder().size();
	}

	public boolean referencesHolder(@Nullable User value) {
		return sameRow(holder, value, User::getId);
	}

	public void changeHolder(@Nullable User value) {
		validateHolder(value);
		if (sameRow(holder, value, User::getId)) {
			if (value != null) value.linkAppealsByHolder(this);
			return;
		}
		User previous = holder;
		holder = value;
		if (previous != null) previous.unlinkAppealsByHolder(this);
		if (value != null) value.linkAppealsByHolder(this);
	}

	private void validateConcludedBy(@Nullable User value) {
		if (value != null) value.getAppealsByConcludedBy().size();
		if (concludedBy != null) concludedBy.getAppealsByConcludedBy().size();
	}

	public boolean referencesConcludedBy(@Nullable User value) {
		return sameRow(concludedBy, value, User::getId);
	}

	public void changeConcludedBy(@Nullable User value) {
		validateConcludedBy(value);
		if (sameRow(concludedBy, value, User::getId)) {
			if (value != null) value.linkAppealsByConcludedBy(this);
			return;
		}
		User previous = concludedBy;
		concludedBy = value;
		if (previous != null) previous.unlinkAppealsByConcludedBy(this);
		if (value != null) value.linkAppealsByConcludedBy(this);
	}

	private void validateWarning(@Nullable Warning value) {
		if (value != null && value.getAppealByWarning() != null && !sameRow(value.getAppealByWarning(), this, Appeal::getId))
		throw new IllegalStateException("Quan hệ appealByWarning đã có đối tượng khác");
		if (warning != null) warning.getAppealByWarning();
	}

	public boolean referencesWarning(@Nullable Warning value) {
		return sameRow(warning, value, Warning::getId);
	}

	public void changeWarning(@Nullable Warning value) {
		validateWarning(value);
		if (sameRow(warning, value, Warning::getId)) {
			if (value != null) value.linkAppealByWarning(this);
			return;
		}
		Warning previous = warning;
		warning = value;
		if (previous != null) previous.unlinkAppealByWarning(this);
		if (value != null) value.linkAppealByWarning(this);
	}

	private void validateBan(@Nullable Ban value) {
		if (value != null && value.getAppealByBan() != null && !sameRow(value.getAppealByBan(), this, Appeal::getId))
		throw new IllegalStateException("Quan hệ appealByBan đã có đối tượng khác");
		if (ban != null) ban.getAppealByBan();
	}

	public boolean referencesBan(@Nullable Ban value) {
		return sameRow(ban, value, Ban::getId);
	}

	public void changeBan(@Nullable Ban value) {
		validateBan(value);
		if (sameRow(ban, value, Ban::getId)) {
			if (value != null) value.linkAppealByBan(this);
			return;
		}
		Ban previous = ban;
		ban = value;
		if (previous != null) previous.unlinkAppealByBan(this);
		if (value != null) value.linkAppealByBan(this);
	}

	private void validateReportCase(@Nullable ReportCase value) {
		if (value != null && value.getAppealByReportCase() != null && !sameRow(value.getAppealByReportCase(), this, Appeal::getId))
		throw new IllegalStateException("Quan hệ appealByReportCase đã có đối tượng khác");
		if (reportCase != null) reportCase.getAppealByReportCase();
	}

	public boolean referencesReportCase(@Nullable ReportCase value) {
		return sameRow(reportCase, value, ReportCase::getId);
	}

	public void changeReportCase(@Nullable ReportCase value) {
		validateReportCase(value);
		if (sameRow(reportCase, value, ReportCase::getId)) {
			if (value != null) value.linkAppealByReportCase(this);
			return;
		}
		ReportCase previous = reportCase;
		reportCase = value;
		if (previous != null) previous.unlinkAppealByReportCase(this);
		if (value != null) value.linkAppealByReportCase(this);
	}

	private void validatePost(@Nullable Post value) {
		if (value != null) value.getAppealsByPost().size();
		if (post != null) post.getAppealsByPost().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkAppealsByPost(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkAppealsByPost(this);
		if (value != null) value.linkAppealsByPost(this);
	}

	public void changeNotificationByAppeal(@Nullable Notification value) {
		if (value != null) {
			value.changeAppeal(this);
		} else if (notificationByAppeal != null) {
			notificationByAppeal.changeAppeal(null);
		}
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkNotificationByAppeal(Notification value) {
		Objects.requireNonNull(value);
		if (!value.referencesAppeal(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationByAppeal != null && !sameRow(notificationByAppeal, value, Notification::getId))
			throw new IllegalStateException("Quan hệ notificationByAppeal đã có đối tượng khác");
		notificationByAppeal = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkNotificationByAppeal(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesAppeal(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationByAppeal != null && sameRow(notificationByAppeal, value, Notification::getId) && notificationByAppeal.referencesAppeal(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(notificationByAppeal, value, Notification::getId)) notificationByAppeal = null;
	}

	public List<AppealEvidence> getEvidences() {
		return Collections.unmodifiableList(evidences);
	}

	public void addToEvidences(AppealEvidence value) {
		Objects.requireNonNull(value).changeAppeal(this);
	}

	public void removeFromEvidences(AppealEvidence value) {
		Objects.requireNonNull(value);
		if (value.referencesAppeal(this)) value.changeAppeal(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkEvidences(AppealEvidence value) {
		Objects.requireNonNull(value);
		if (!value.referencesAppeal(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (evidences.stream().noneMatch(item -> sameRow(item, value, AppealEvidence::getId))) evidences.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkEvidences(AppealEvidence value) {
		Objects.requireNonNull(value);
		if (value.referencesAppeal(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (evidences.stream().anyMatch(item -> sameRow(item, value, AppealEvidence::getId) && item.referencesAppeal(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		evidences.removeIf(item -> sameRow(item, value, AppealEvidence::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
