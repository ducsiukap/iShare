package vn.ishare.notification.repository;
import java.util.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import vn.ishare.notification.entity.NotificationEmail;
public interface NotificationEmailRepository extends JpaRepository<NotificationEmail,Long> {
 @Query("select e.id from NotificationEmail e where e.status=vn.ishare.notification.enums.EmailStatus.PENDING and e.eventType in (vn.ishare.notification.enums.EmailEventType.PASSWORD_CHANGED,vn.ishare.notification.enums.EmailEventType.GOOGLE_LINKED,vn.ishare.notification.enums.EmailEventType.DELETION_WARNING,vn.ishare.notification.enums.EmailEventType.BANNED) and (e.lastAttemptAt is null or e.lastAttemptAt<=:cutoff) order by e.id")
 List<Long> ready(@Param("cutoff") java.time.Instant cutoff,Pageable page);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select e from NotificationEmail e where e.id=:id")
 Optional<NotificationEmail> lock(@Param("id") long id);
}
