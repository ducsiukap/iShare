package vn.ishare.user.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.user.entity.RefreshTokenHistory;

public interface RefreshTokenHistoryRepository extends JpaRepository<RefreshTokenHistory, Long> {
    Optional<RefreshTokenHistory> findByTokenHash(String hash);
}
