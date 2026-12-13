package vn.ishare.administration.repository.sanction;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import vn.ishare.administration.entity.Ban;
import vn.ishare.administration.enums.*;
public interface BanRepository extends JpaRepository<Ban,Long> {
 interface CurrentBan {
  long getId();String getReason();BanKind getKind();Integer getDuration();Instant getStartedAt();
  Long getAppealId();AppealStatus getAppealStatus();AppealConclusion getAppealConclusion();String getAppealReason();
 }
 @Query("select b.id as id,b.reason as reason,b.kind as kind,b.duration as duration,b.startedAt as startedAt,a.id as appealId,a.status as appealStatus,a.conclusion as appealConclusion,a.conclusionReason as appealReason from Ban b left join b.appealByBan a where b.bannedUser.id=:userId and b.status=vn.ishare.administration.enums.BanStatus.ACTIVE order by b.startedAt desc,b.id desc")
 List<CurrentBan> currentForUser(@Param("userId") long userId,Pageable page);

 boolean existsByBannedUser_IdAndStatus(long userId, vn.ishare.administration.enums.BanStatus status);
 long countByBannedUser_IdAndStatusIn(long userId, java.util.Collection<vn.ishare.administration.enums.BanStatus> statuses);
 java.util.List<Ban> findByReportCase_Id(long caseId);
 @Query("select distinct b.reportCase.id from Ban b where b.reportCase.id in :caseIds")
 java.util.List<Long> findCaseIdsHavingBan(@Param("caseIds") java.util.Collection<Long> caseIds);
 /** Active temporary bans whose N x 24 hours are over; native because the end is started_at plus a column. */
 @Query(value="select id from bans where status='ACTIVE' and kind='TEMPORARY' and started_at + duration * interval '24 hours' <= :now order by id",nativeQuery=true)
 java.util.List<Long> findDueTemporaryBanIds(@Param("now") Instant now);
 interface ForUser {
  Long getId(); vn.ishare.administration.enums.BanKind getKind(); Integer getDuration(); Instant getStartedAt(); String getReason();
  vn.ishare.administration.enums.BanStatus getStatus(); Long getBannedById(); Long getCaseId();
 }
 @Query("select b.id as id, b.kind as kind, b.duration as duration, b.startedAt as startedAt, b.reason as reason, b.status as status, bb.id as bannedById, rc.id as caseId from Ban b left join b.bannedBy bb join b.reportCase rc where b.bannedUser.id=:userId order by b.startedAt desc, b.id desc")
 java.util.List<ForUser> findForUser(@Param("userId") long userId);
}
