package vn.ishare.administration.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.administration.entity.Report;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "report_evidences")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReportEvidence {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "image", nullable = false, columnDefinition = "text")
	private String image;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "report_id", nullable = false)
	private @Nullable Report report;

	public ReportEvidence(
		String image,
		Report report) {
		Objects.requireNonNull(image, "Trường image không được trống");
		validateReport(report);
		this.image = image;
		changeReport(report);
	}

	/** Evidence of a just-submitted report; the inverse list is not touched. */
	public static ReportEvidence of(String image, Report report) {
		Objects.requireNonNull(image, "Trường image không được trống");
		Objects.requireNonNull(report, "Quan hệ report không được trống");
		ReportEvidence value = new ReportEvidence();
		value.image = image;
		value.report = report;
		return value;
	}

	private void validateReport(@Nullable Report value) {
		Objects.requireNonNull(value, "Quan hệ report không được trống");
		if (value != null) value.getEvidences().size();
		if (report != null) report.getEvidences().size();
	}

	public boolean referencesReport(@Nullable Report value) {
		return sameRow(report, value, Report::getId);
	}

	public void changeReport(@Nullable Report value) {
		validateReport(value);
		if (sameRow(report, value, Report::getId)) {
			if (value != null) value.linkEvidences(this);
			return;
		}
		Report previous = report;
		report = value;
		if (previous != null) previous.unlinkEvidences(this);
		if (value != null) value.linkEvidences(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
