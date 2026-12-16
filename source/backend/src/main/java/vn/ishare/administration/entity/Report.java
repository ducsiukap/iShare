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
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.entity.ReportEvidence;
import vn.ishare.administration.enums.ReportReason;
import vn.ishare.notification.entity.Notification;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "reports")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "reason", nullable = false, length = 30)
	private ReportReason reason;

	@Column(name = "description", nullable = true, columnDefinition = "text")
	private @Nullable String description;

	@Column(name = "is_ai_created", nullable = false)
	private boolean isAiCreated;

	@Column(name = "scan_score", nullable = true)
	private @Nullable Double scanScore;

	@Column(name = "reported_at", nullable = false, columnDefinition = "timestamptz")
	private Instant reportedAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "report_case_id", nullable = false)
	private @Nullable ReportCase reportCase;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "reporter_id", nullable = true)
	private @Nullable User reporter;

	@OneToMany(mappedBy = "report", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Notification> notificationsByReport = new ArrayList<>();

	@OneToMany(mappedBy = "report", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ReportEvidence> evidences = new ArrayList<>();

	public Report(
		ReportReason reason,
		@Nullable String description,
		boolean isAiCreated,
		@Nullable Double scanScore,
		Instant reportedAt,
		ReportCase reportCase,
		@Nullable User reporter) {
		Objects.requireNonNull(reason, "Trường reason không được trống");
		Objects.requireNonNull(reportedAt, "Trường reportedAt không được trống");
		validateReportCase(reportCase);
		validateReporter(reporter);
		this.reason = reason;
		this.description = description;
		this.isAiCreated = isAiCreated;
		this.scanScore = scanScore;
		this.reportedAt = reportedAt;
		changeReportCase(reportCase);
		changeReporter(reporter);
	}

	/** A user's own report; no inverse list is touched. */
	public static Report submit(ReportReason reason, @Nullable String description, Instant reportedAt, ReportCase reportCase, User reporter) {
		Objects.requireNonNull(reason, "Trường reason không được trống");
		Objects.requireNonNull(reportedAt, "Trường reportedAt không được trống");
		Objects.requireNonNull(reportCase, "Quan hệ reportCase không được trống");
		Objects.requireNonNull(reporter, "Quan hệ reporter không được trống");
		Report value = new Report();
		value.reason = reason;
		value.description = description;
		value.isAiCreated = false;
		value.reportedAt = reportedAt;
		value.reportCase = reportCase;
		value.reporter = reporter;
		return value;
	}

	public static Report fromAi(ReportReason reason, double score, Instant reportedAt, ReportCase reportCase) {
		Report value = new Report();
		value.reason = Objects.requireNonNull(reason);
		value.isAiCreated = true;
		value.scanScore = score;
		value.reportedAt = Objects.requireNonNull(reportedAt);
		value.reportCase = Objects.requireNonNull(reportCase);
		return value;
	}

	private void validateReportCase(@Nullable ReportCase value) {
		Objects.requireNonNull(value, "Quan hệ reportCase không được trống");
		if (value != null) value.getReports().size();
		if (reportCase != null) reportCase.getReports().size();
	}

	public boolean referencesReportCase(@Nullable ReportCase value) {
		return sameRow(reportCase, value, ReportCase::getId);
	}

	public void changeReportCase(@Nullable ReportCase value) {
		validateReportCase(value);
		if (sameRow(reportCase, value, ReportCase::getId)) {
			if (value != null) value.linkReports(this);
			return;
		}
		ReportCase previous = reportCase;
		reportCase = value;
		if (previous != null) previous.unlinkReports(this);
		if (value != null) value.linkReports(this);
	}

	private void validateReporter(@Nullable User value) {
		if (value != null) value.getReportsByReporter().size();
		if (reporter != null) reporter.getReportsByReporter().size();
	}

	public boolean referencesReporter(@Nullable User value) {
		return sameRow(reporter, value, User::getId);
	}

	public void changeReporter(@Nullable User value) {
		validateReporter(value);
		if (sameRow(reporter, value, User::getId)) {
			if (value != null) value.linkReportsByReporter(this);
			return;
		}
		User previous = reporter;
		reporter = value;
		if (previous != null) previous.unlinkReportsByReporter(this);
		if (value != null) value.linkReportsByReporter(this);
	}

	public List<Notification> getNotificationsByReport() {
		return Collections.unmodifiableList(notificationsByReport);
	}

	public void addToNotificationsByReport(Notification value) {
		Objects.requireNonNull(value).changeReport(this);
	}

	public void removeFromNotificationsByReport(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesReport(this)) value.changeReport(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkNotificationsByReport(Notification value) {
		Objects.requireNonNull(value);
		if (!value.referencesReport(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByReport.stream().noneMatch(item -> sameRow(item, value, Notification::getId))) notificationsByReport.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkNotificationsByReport(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesReport(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByReport.stream().anyMatch(item -> sameRow(item, value, Notification::getId) && item.referencesReport(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		notificationsByReport.removeIf(item -> sameRow(item, value, Notification::getId));
	}

	public List<ReportEvidence> getEvidences() {
		return Collections.unmodifiableList(evidences);
	}

	public void addToEvidences(ReportEvidence value) {
		Objects.requireNonNull(value).changeReport(this);
	}

	public void removeFromEvidences(ReportEvidence value) {
		Objects.requireNonNull(value);
		if (value.referencesReport(this)) value.changeReport(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkEvidences(ReportEvidence value) {
		Objects.requireNonNull(value);
		if (!value.referencesReport(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (evidences.stream().noneMatch(item -> sameRow(item, value, ReportEvidence::getId))) evidences.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkEvidences(ReportEvidence value) {
		Objects.requireNonNull(value);
		if (value.referencesReport(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (evidences.stream().anyMatch(item -> sameRow(item, value, ReportEvidence::getId) && item.referencesReport(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		evidences.removeIf(item -> sameRow(item, value, ReportEvidence::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
