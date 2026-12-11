package vn.ishare.statistics.repository;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.statistics.entity.EarnedTitle;
public interface ProfileTitleRepository extends JpaRepository<EarnedTitle,Long> {boolean existsByUser_IdAndWeek(long userId,Instant week);}
