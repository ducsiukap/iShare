package vn.ishare.statistics.dto.response;
import java.time.Instant;
import java.util.List;
public record RewardSummary(List<BadgeView> badges,TitleView weeklyTitle){
 public RewardSummary {badges=List.copyOf(badges);}
 public record BadgeView(long id,String name,Instant earnedAt) {}
 public record TitleView(String name,String closedWeekId) {}
}
