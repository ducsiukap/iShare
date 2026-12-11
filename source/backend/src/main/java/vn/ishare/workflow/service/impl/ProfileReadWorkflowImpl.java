package vn.ishare.workflow.service.impl;
import java.util.Optional;
import org.springframework.stereotype.Service;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.exception.*;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.interaction.service.interfaces.InteractionProfileQueryService;
import vn.ishare.statistics.service.interfaces.RewardProfileQueryService;
import vn.ishare.workflow.mapper.ProfileViewMapper;
import vn.ishare.workflow.dto.response.ProfileView;
import vn.ishare.workflow.service.interfaces.ProfileReadWorkflow;
@Service
public class ProfileReadWorkflowImpl implements ProfileReadWorkflow {
 private final UserPresentationService presentations;private final UserProfileQueryService users;private final ViewerAccessService viewers;private final InteractionProfileQueryService interactions;private final RewardProfileQueryService rewards;private final ProfileViewMapper mapper;
 public ProfileReadWorkflowImpl(UserProfileQueryService users,ViewerAccessService viewers,InteractionProfileQueryService interactions,RewardProfileQueryService rewards,ProfileViewMapper mapper,UserPresentationService presentations){this.presentations=presentations;this.users=users;this.viewers=viewers;this.interactions=interactions;this.rewards=rewards;this.mapper=mapper;}
 public ProfileView view(String username,Optional<CurrentUser> actor){
  var viewer=viewers.resolveViewer(actor);var base=users.view(username);
  var counts=interactions.counts(base.userId());var earned=rewards.earnedForProfile(base.userId());
  var identity=presentations.present(java.util.Set.of(base.userId()),viewer,UserPresentationService.Surface.PROFILE).get(base.userId());
  if(identity.accountStatus()!=base.status() || !identity.contentVisible())throw new BusinessException(CommonErrorCode.NOT_FOUND);
  users.requireStillVisible(base);
  if(!viewer.equals(viewers.resolveViewer(actor))) throw new BusinessException(CommonErrorCode.CONFLICT);
  return mapper.map(base,viewer,counts,earned);
 }
}
