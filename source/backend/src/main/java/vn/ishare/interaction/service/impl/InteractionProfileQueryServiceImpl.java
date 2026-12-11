package vn.ishare.interaction.service.impl;
import java.util.List;
import java.util.function.LongFunction;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.PageRequest;
import vn.ishare.interaction.repository.ProfileFollowRepository;
import vn.ishare.interaction.dto.response.FollowCounts;
import vn.ishare.interaction.service.interfaces.InteractionProfileQueryService;
import vn.ishare.user.service.interfaces.UserProfileQueryService;
@Service
public class InteractionProfileQueryServiceImpl implements InteractionProfileQueryService {
 private final ProfileFollowRepository follows;private final UserProfileQueryService users;
 public InteractionProfileQueryServiceImpl(ProfileFollowRepository follows,UserProfileQueryService users){this.follows=follows;this.users=users;}
 public FollowCounts counts(long id){return new FollowCounts(count(after->follows.followerIds(id,after,PageRequest.of(0,200))),count(after->follows.followingIds(id,after,PageRequest.of(0,200))));}
 private long count(LongFunction<List<Long>> page){
  long after=0,total=0;
  while(true){var ids=page.apply(after);if(ids.isEmpty()) return total;total+=users.countActiveUsers(ids);after=ids.getLast();if(ids.size()<200) return total;}
 }
}
