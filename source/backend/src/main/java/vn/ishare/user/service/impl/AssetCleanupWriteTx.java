package vn.ishare.user.service.impl;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.user.repository.*;
import vn.ishare.user.entity.UserAssetCleanupPlan;
@Service
public class AssetCleanupWriteTx implements vn.ishare.user.service.interfaces.UserAssetCleanupPlanService {
 private final UserAssetCleanupPlanRepository plans;private final AvatarAssetRepository assets;private final ProfileRepository profiles;
 public AssetCleanupWriteTx(UserAssetCleanupPlanRepository plans,AvatarAssetRepository assets,ProfileRepository profiles){this.plans=plans;this.assets=assets;this.profiles=profiles;}
 @Transactional(propagation=Propagation.MANDATORY) public long stage(long id){
  var profile=profiles.lockForUser(id).orElse(null);String legacy=profile==null?null:profile.getLegacyAvatarUrl()!=null?profile.getLegacyAvatarUrl():profile.getAvatarAssetId()==null?profile.getAvatar():null;
  String fingerprint=null;if(legacy!=null)try{fingerprint=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(legacy.getBytes(StandardCharsets.UTF_8)));}catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
  var plan=plans.findByUserId(id).orElse(null);if(plan==null)plan=plans.saveAndFlush(new UserAssetCleanupPlan(id,fingerprint));
  for(var asset:assets.findByUserId(id))asset.stageErasure(plan.getId());return plan.getId();
 }
 @Transactional public boolean finish(long id){var plan=plans.findById(id).orElseThrow(()->new vn.ishare.common.exception.BusinessException(vn.ishare.common.exception.CommonErrorCode.NOT_FOUND));boolean done=plan.getLegacyFingerprint()==null && assets.findByCleanupPlanId(id).stream().allMatch(asset->asset.getState().equals("DELETED"));if(done)plan.completed();return done;}
}
