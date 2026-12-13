package vn.ishare.notification.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.notification.entity.CountedUpvoter;

public interface CountedUpvoterRepository extends JpaRepository<CountedUpvoter, Long> {
	boolean existsByNotificationIdAndUpvoterId(long notificationId, long upvoterId);
	long countByNotificationId(long notificationId);
}
