package vn.ishare.user.repository;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.user.entity.UserWarningStatus;

public interface UserWarningStatusRepository extends JpaRepository<UserWarningStatus, Long> {
    Optional<UserWarningStatus> findByUser_Id(long userId);

    @Query("select w.banEndsAt from UserWarningStatus w where w.user.id=:userId")
    Optional<Instant> banDeadline(@Param("userId") long userId);

    @Query("select w.user.id from UserWarningStatus w where w.warningCount>0 and w.probationEndsAt<=:now order by w.id")
    java.util.List<Long> findUserIdsWithLapsedProbation(@Param("now") Instant now);
}
