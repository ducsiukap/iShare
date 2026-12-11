package vn.ishare.administration.repository;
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
}
