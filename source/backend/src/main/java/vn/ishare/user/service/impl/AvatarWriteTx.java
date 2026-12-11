package vn.ishare.user.service.impl;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.exception.*;
import vn.ishare.common.storage.StoredFile;
import vn.ishare.user.entity.*;
import vn.ishare.user.enums.Destination;
import vn.ishare.user.repository.*;
import vn.ishare.user.service.interfaces.SessionService;
@Service
public class AvatarWriteTx {
 public record Replacement(String url,Long oldAssetId,boolean legacyPending) {}
 public record Claim(long assetId,String token,StoredFile file) {}
 private final UserRepository users;private final ProfileRepository profiles;private final AvatarAssetRepository assets;private final SessionService sessions;private final Clock clock;
 public AvatarWriteTx(UserRepository users,ProfileRepository profiles,AvatarAssetRepository assets,SessionService sessions,Clock clock){this.users=users;this.profiles=profiles;this.assets=assets;this.sessions=sessions;this.clock=clock;}
 private User admitted(CurrentUser actor){var user=users.findByIdForUpdate(actor.userId()).orElseThrow(()->new BusinessException(CommonErrorCode.UNAUTHENTICATED));sessions.requireUsable(actor,clock.instant());var access=sessions.accessForLockedUser(user);if(access.destination()!=Destination.APP && access.destination()!=Destination.SETUP) throw new BusinessException(CommonErrorCode.ACCESS_DENIED);return user;}
 @Transactional public long reserve(CurrentUser actor,String key){admitted(actor);return assets.saveAndFlush(new AvatarAsset(actor.userId(),key,clock.instant())).getId();}
 @Transactional public Replacement replace(CurrentUser actor,long id,StoredFile file){
  var user=admitted(actor);var profile=profiles.lockForUser(actor.userId()).orElse(null);var asset=assets.lock(id).orElseThrow();
  if(asset.getUserId()!=actor.userId() || !asset.getState().equals("RESERVED") || !asset.getPublicId().equals(file.publicId()) || !"image".equals(file.resourceType())) throw new BusinessException(CommonErrorCode.CONFLICT);
  Long old=profile==null?null:profile.getAvatarAssetId();if(old!=null) assets.lock(old).orElseThrow().pending();
  asset.attach(file);if(profile==null)profile=new Profile(null,null,null,user);profile.replaceAvatar(file.url(),id);profiles.saveAndFlush(profile);
  return new Replacement(file.url(),old,profile.getLegacyAvatarUrl()!=null);
 }
 @Transactional public Claim claim(long id){
  long owner=assets.owner(id).orElseThrow(()->new BusinessException(CommonErrorCode.NOT_FOUND));users.findByIdForUpdate(owner).orElseThrow();var profile=profiles.lockForUser(owner).orElse(null);var asset=assets.lock(id).orElseThrow();
  if(profile!=null && java.util.Objects.equals(profile.getAvatarAssetId(),id)) return null;
  asset.claim();return new Claim(id,asset.getClaimToken(),asset.stored());
 }
 @Transactional public void ack(Claim claim){var asset=assets.lock(claim.assetId()).orElseThrow();if("DELETING".equals(asset.getState()) && java.util.Objects.equals(asset.getClaimToken(),claim.token()))asset.deleted();}
 @Transactional(readOnly=true) public vn.ishare.user.dto.response.AvatarAssetInventory inventory(long id){var asset=assets.findById(id).orElseThrow();String legacy=profiles.findByUser_Id(asset.getUserId()).map(Profile::getLegacyAvatarUrl).orElse(null);return new vn.ishare.user.dto.response.AvatarAssetInventory(asset.getId(),asset.getUserId(),asset.getPublicId(),asset.getState(),asset.getCreatedAt(),legacy);}
}
