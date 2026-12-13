package vn.ishare.administration.repository.report;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.enums.ReportConclusion;
import vn.ishare.administration.enums.ReportTargetType;

public interface ReportCaseRepository extends JpaRepository<ReportCase, Long> {

	/** One open case with its report count and heaviest reason weight (BR-M08-06). */
	interface QueueRow {
		Long getId();
		ReportTargetType getTargetType();
		Long getReportedUserId();
		Instant getOpenedAt();
		boolean getBanRequest();
		Long getHolderId();
		Instant getLastHolderActionAt();
		long getReportCount();
		int getMaxWeight();
	}

	interface ResolvedRow {
		Long getId();
		ReportConclusion getConclusion();
		String getConclusionReason();
		Instant getConcludedAt();
		Long getConcludedById();
	}

	/** Weights: 10 for harassment-like reasons, 5 for misinformation and plagiarism, 2 for spam and other. */
	@Query("""
		select c.id as id, c.targetType as targetType, u.id as reportedUserId, c.openedAt as openedAt,
		       c.isBanRequest as banRequest, h.id as holderId, c.lastHolderActionAt as lastHolderActionAt,
		       count(r) as reportCount,
		       max(case when r.reason in (
		             vn.ishare.administration.enums.ReportReason.HARASSMENT,
		             vn.ishare.administration.enums.ReportReason.HATE,
		             vn.ishare.administration.enums.ReportReason.SEXUAL,
		             vn.ishare.administration.enums.ReportReason.VIOLENCE,
		             vn.ishare.administration.enums.ReportReason.SYSTEMATIC_HARASSMENT,
		             vn.ishare.administration.enums.ReportReason.FAKE_GROUP) then 10
		           when r.reason in (
		             vn.ishare.administration.enums.ReportReason.MISINFORMATION,
		             vn.ishare.administration.enums.ReportReason.PLAGIARISM) then 5
		           else 2 end) as maxWeight
		from ReportCase c
		join c.reportedUser u
		left join c.holder h
		join c.reports r
		where c.status = vn.ishare.administration.enums.ReportStatus.OPEN and c.targetType in :types
		group by c.id, c.targetType, u.id, c.openedAt, c.isBanRequest, h.id, c.lastHolderActionAt
		""")
	List<QueueRow> findOpenQueueRows(@Param("types") Collection<ReportTargetType> types);

	@EntityGraph(attributePaths = {"reportedUser", "holder", "concludedBy"})
	@Query("select c from ReportCase c where c.id = :id")
	Optional<ReportCase> findDetailById(@Param("id") long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from ReportCase c where c.id = :id")
	Optional<ReportCase> findByIdForUpdate(@Param("id") long id);

	/** An open case on this user, if any. Locking keeps two first reports from opening two cases. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
		select c from ReportCase c
		where c.targetType = vn.ishare.administration.enums.ReportTargetType.USER
		  and c.reportedUser.id = :userId and c.status = vn.ishare.administration.enums.ReportStatus.OPEN
		""")
	Optional<ReportCase> findOpenOnUserForUpdate(@Param("userId") long userId);

	@Query("""
		select c.id as id, c.conclusion as conclusion, c.conclusionReason as conclusionReason,
		       c.concludedAt as concludedAt, cb.id as concludedById
		from ReportCase c left join c.concludedBy cb
		where c.targetType = vn.ishare.administration.enums.ReportTargetType.USER
		  and c.reportedUser.id = :userId and c.status = vn.ishare.administration.enums.ReportStatus.RESOLVED
		order by c.concludedAt desc, c.id desc
		""")
	List<ResolvedRow> findResolvedOnUser(@Param("userId") long userId);
}
