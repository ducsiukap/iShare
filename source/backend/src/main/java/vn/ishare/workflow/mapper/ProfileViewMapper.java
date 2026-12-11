package vn.ishare.workflow.mapper;
import java.util.List;
import org.springframework.stereotype.Component;
import vn.ishare.user.dto.response.*;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.statistics.dto.response.RewardSummary;
import vn.ishare.interaction.dto.response.FollowCounts;
import vn.ishare.workflow.dto.response.ProfileView;
@Component
public class ProfileViewMapper {
 public ProfileView map(UserProfileSnapshot base,ViewerContext viewer,FollowCounts follows,RewardSummary earned){
  boolean own=viewer.authenticated() && viewer.userId()==base.userId();
  return new ProfileView(base.userId(),base.username(),base.displayName(),base.avatarUrl(),base.bio(),base.gradeLevel(),base.joinedAt(),base.points(),earned.badges(),earned.weeklyTitle(),follows.followers(),follows.following(),own,base.status()==AccountStatus.BANNED,viewer.authenticated() && !own,own?List.of("posts","bookmark","deleted"):List.of("posts"));
 }
}
