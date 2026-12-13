package vn.ishare.notification.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.notification.entity.NotificationSetting;

public interface NotificationSettingRepository extends JpaRepository<NotificationSetting, Long> {

	Optional<NotificationSetting> findByUserId(long userId);
}
