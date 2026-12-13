package vn.ishare.administration.repository.report;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import vn.ishare.administration.entity.ReportEvidence;

public interface ReportEvidenceRepository extends JpaRepository<ReportEvidence, Long> {

	interface Row {
		Long getReportId();
		String getImage();
	}

	@Query("select e.report.id as reportId, e.image as image from ReportEvidence e where e.report.id in :reportIds order by e.id")
	List<Row> findByReportIds(@Param("reportIds") Collection<Long> reportIds);
}
