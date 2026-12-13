package vn.ishare.administration.repository.report;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import vn.ishare.administration.entity.Report;

public interface ReportRepository extends JpaRepository<Report, Long> {

	/** Reports of one case, oldest first; the reporter is null for an AI item. */
	@Query("select r from Report r left join fetch r.reporter where r.reportCase.id = :caseId order by r.reportedAt asc, r.id asc")
	List<Report> findByCaseWithReporter(@Param("caseId") long caseId);

	@Query("select distinct r.reporter.id from Report r where r.reportCase.id = :caseId and r.isAiCreated = false and r.reporter is not null")
	List<Long> findUserReporterIds(@Param("caseId") long caseId);

	boolean existsByReportCase_IdAndReporter_Id(long caseId, long reporterId);

	/** A reporter's reports already concluded since {@code since}, and how many of them were dismissed on this user. */
	interface Concentration {
		Long getReporterId();
		long getProcessed();
		long getDismissedOnTarget();
	}

	@Query("""
		select r.reporter.id as reporterId, count(r) as processed,
		       sum(case when c.conclusion = vn.ishare.administration.enums.ReportConclusion.DISMISSED
		                 and c.reportedUser.id = :targetUserId then 1 else 0 end) as dismissedOnTarget
		from Report r join r.reportCase c
		where r.reporter.id in :reporterIds and r.isAiCreated = false
		  and c.status = vn.ishare.administration.enums.ReportStatus.RESOLVED and c.concludedAt >= :since
		group by r.reporter.id
		""")
	List<Concentration> concentrationOnUser(
		@Param("reporterIds") Collection<Long> reporterIds, @Param("targetUserId") long targetUserId, @Param("since") Instant since);

	/** A reporter's recent submissions, for the rate limit. */
	long countByReporter_IdAndReportedAtAfter(long reporterId, Instant since);
}
