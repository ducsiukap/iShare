package vn.ishare.workflow.dto.response;
import java.time.Instant;
import java.util.List;
import vn.ishare.user.enums.GradeLevel;
import vn.ishare.statistics.dto.response.RewardSummary.*;
public record ProfileView(long id,String username,String displayName,String avatarUrl,String bio,GradeLevel gradeLevel,Instant joinedAt,int points,List<BadgeView> badges,TitleView weeklyTitle,long followers,long following,boolean isOwner,boolean isBanned,boolean canMessage,List<String> tabs) {
 public ProfileView {badges=List.copyOf(badges);tabs=List.copyOf(tabs);}
}
