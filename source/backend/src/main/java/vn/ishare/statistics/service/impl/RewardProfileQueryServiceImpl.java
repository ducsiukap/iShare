package vn.ishare.statistics.service.impl;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.statistics.repository.*;
import vn.ishare.statistics.dto.response.RewardSummary;
import vn.ishare.statistics.enums.LeaderboardPeriod;
import vn.ishare.statistics.service.interfaces.RewardProfileQueryService;
@Service @Transactional(readOnly=true)
public class RewardProfileQueryServiceImpl implements RewardProfileQueryService {
 private final ProfileRewardRepository badges;private final ProfileTitleRepository titles;private final ProfileLeaderboardRepository boards;private final Clock clock;
 public RewardProfileQueryServiceImpl(ProfileRewardRepository badges,ProfileTitleRepository titles,ProfileLeaderboardRepository boards,Clock clock){this.badges=badges;this.titles=titles;this.boards=boards;this.clock=clock;}
 public RewardSummary earnedForProfile(long id){
  var earned=badges.earned(id).stream().map(row->new RewardSummary.BadgeView(row.getBadgeId(),row.getName(),row.getAchievedAt())).toList();
  RewardSummary.TitleView title=null;var board=boards.findByPeriod(LeaderboardPeriod.WEEK).orElse(null);
  if(board!=null && board.getPeriodStart()!=null && !board.getComputedAt().isAfter(clock.instant()) && !board.getComputedAt().isBefore(board.getPeriodStart().plus(Duration.ofDays(7))) && titles.existsByUser_IdAndWeek(id,board.getPeriodStart())) title=new RewardSummary.TitleView("Ngôi sao tuần",board.getPeriodStart().toString());
  return new RewardSummary(earned,title);
 }
}
