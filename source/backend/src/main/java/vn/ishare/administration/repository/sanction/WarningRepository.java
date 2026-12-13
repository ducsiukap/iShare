package vn.ishare.administration.repository.sanction;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import vn.ishare.administration.entity.Warning;

public interface WarningRepository extends JpaRepository<Warning, Long> {

	List<Warning> findByReportCase_Id(long caseId);

	/** What was already issued inside one case, for the "warn again" confirmation. */
	interface InCase {
		Long getWarnedUserId();
		Long getIssuedById();
		String getReason();
		java.time.Instant getIssuedAt();
		vn.ishare.administration.enums.WarningLevel getLevelAfter();
	}

	@Query("select w.warnedUser.id as warnedUserId, i.id as issuedById, w.reason as reason, w.issuedAt as issuedAt, w.levelAfter as levelAfter "
		+ "from Warning w left join w.issuedBy i where w.reportCase.id = :caseId and w.status <> vn.ishare.administration.enums.WarningStatus.OVERTURNED order by w.issuedAt, w.id")
	List<InCase> findInCase(@Param("caseId") long caseId);

	@Query("select distinct w.reportCase.id from Warning w where w.reportCase.id in :caseIds")
	List<Long> findCaseIdsHavingWarning(@Param("caseIds") Collection<Long> caseIds);

	interface ForUser {
		Long getId();
		java.time.Instant getIssuedAt();
		String getReason();
		vn.ishare.administration.enums.WarningStatus getStatus();
		vn.ishare.administration.enums.WarningLevel getLevelAfter();
		boolean getIssuedByAi();
		Long getIssuedById();
		Long getCaseId();
	}

	@Query("select w.id as id, w.issuedAt as issuedAt, w.reason as reason, w.status as status, w.levelAfter as levelAfter, "
		+ "w.isIssuedByAi as issuedByAi, i.id as issuedById, rc.id as caseId "
		+ "from Warning w left join w.issuedBy i left join w.reportCase rc where w.warnedUser.id = :userId order by w.issuedAt desc, w.id desc")
	List<ForUser> findForUser(@Param("userId") long userId);
}
