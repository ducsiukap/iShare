package vn.ishare.statistics.repository;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.statistics.entity.Leaderboard;
import vn.ishare.statistics.enums.LeaderboardPeriod;
public interface ProfileLeaderboardRepository extends JpaRepository<Leaderboard,Long> {Optional<Leaderboard> findByPeriod(LeaderboardPeriod period);}
