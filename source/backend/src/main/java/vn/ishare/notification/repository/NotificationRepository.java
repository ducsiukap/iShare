package vn.ishare.notification.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.notification.entity.Notification;
public interface NotificationRepository extends JpaRepository<Notification,Long> {}
