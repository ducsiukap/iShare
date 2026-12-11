package vn.ishare.statistics.repository;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.statistics.entity.EarnedBadge;
public interface ProfileRewardRepository extends JpaRepository<EarnedBadge,Long> {
 interface Earned {Long getBadgeId();String getName();Instant getAchievedAt();}
 @Query("select e.badge.id as badgeId,e.badge.name as name,e.achievedAt as achievedAt from EarnedBadge e where e.user.id=:id order by e.achievedAt,e.id")
 List<Earned> earned(@Param("id") long id);
}
