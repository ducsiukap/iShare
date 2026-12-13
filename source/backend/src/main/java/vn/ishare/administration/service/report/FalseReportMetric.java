package vn.ishare.administration.service.report;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import vn.ishare.administration.repository.report.ReportRepository;
import vn.ishare.administration.repository.report.ReportRepository.Concentration;

/**
 * A reporter's concentration on a subject: of the reports they got concluded in the last
 * 90 × 24 hours, the share that were dismissed and aimed at this subject (BR-M08-19). A staff aid
 * only; nothing is punished automatically (BR-M08-18).
 */
@Component
public class FalseReportMetric {

	static final Duration WINDOW = Duration.ofHours(90 * 24L);

	private final ReportRepository reports;

	public FalseReportMetric(ReportRepository reports) {
		this.reports = reports;
	}

	/** Reporters with nothing concluded in the window have no entry: the denominator would be zero. */
	public Map<Long, Double> onUser(Collection<Long> reporterIds, long targetUserId, Instant now) {
		Map<Long, Double> result = new HashMap<>();
		if (reporterIds.isEmpty()) return result;
		for (Concentration row : reports.concentrationOnUser(reporterIds, targetUserId, now.minus(WINDOW))) {
			if (row.getProcessed() > 0) result.put(row.getReporterId(), (double) row.getDismissedOnTarget() / row.getProcessed());
		}
		return result;
	}
}
