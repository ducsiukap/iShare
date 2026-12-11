package vn.ishare.user.repository;

import java.time.Instant;
import java.util.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.user.dto.internal.SessionLocator;
import vn.ishare.user.entity.LoginSession;

public interface LoginSessionRepository extends JpaRepository<LoginSession, Long> {
    boolean existsByIdAndUser_IdAndAccessExpiresAtAfter(long id, long userId, Instant now);

    @Query("select new vn.ishare.user.dto.internal.SessionLocator(s.user.id,s.id) from LoginSession s where s.refreshToken=:hash")
    Optional<SessionLocator> locateByRefreshHash(@Param("hash") String hash);

    @Query("select new vn.ishare.user.dto.internal.StreamSessionState(u.id,s.id,s.accessExpiresAt,u.role,u.status,u.verificationLevel,w.banEndsAt) from LoginSession s join s.user u left join UserWarningStatus w on w.user.id=u.id where s.id in :ids")
    List<vn.ishare.user.dto.internal.StreamSessionState> streamStates(@Param("ids") Set<Long> ids);

    @Modifying
    @Query("delete from LoginSession s where s.id=:sid and s.user.id=:userId")
    int deleteOwned(@Param("sid") long sid, @Param("userId") long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from LoginSession s where s.id=:sid and s.user.id=:userId")
    Optional<LoginSession> lockOwned(@Param("sid") long sid, @Param("userId") long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from LoginSession s where s.user.id=:userId order by s.id")
    List<LoginSession> lockAllOwned(@Param("userId") long userId);
}
