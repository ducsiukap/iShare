package vn.ishare.notification.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.notification.entity.NotificationEmail;

public interface NotificationEmailRepository extends JpaRepository<NotificationEmail, Long> {

	@Query("""
		select e.id from NotificationEmail e
		where e.status = vn.ishare.notification.enums.EmailStatus.PENDING
			and e.eventType in (
				vn.ishare.notification.enums.EmailEventType.PASSWORD_CHANGED,
				vn.ishare.notification.enums.EmailEventType.GOOGLE_LINKED,
				vn.ishare.notification.enums.EmailEventType.DELETION_WARNING,
				vn.ishare.notification.enums.EmailEventType.BANNED
			)
			and (e.lastAttemptAt is null or e.lastAttemptAt <= :cutoff)
		order by e.id
		""")
	List<Long> ready(@Param("cutoff") Instant cutoff, Pageable page);

	@Query("""
		select e.id from NotificationEmail e
		where e.status = vn.ishare.notification.enums.EmailStatus.PENDING
			and (e.nextAttemptAt is null or e.nextAttemptAt <= :now)
			and (e.leaseUntil is null or e.leaseUntil <= :now)
			and e.attemptsStarted < 4
		order by e.nextAttemptAt asc, e.id asc
		""")
	List<Long> findDueIds(@Param("now") Instant now, Pageable page);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from NotificationEmail e where e.id = :id")
	Optional<NotificationEmail> lock(@Param("id") long id);
}
