package vn.ishare.user.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.user.repository.AvatarAssetRepository;
import vn.ishare.common.service.interfaces.FileStorage;
import vn.ishare.user.service.interfaces.UserAssetCleanupService;

@Service
@Transactional(propagation = Propagation.NEVER)
public class UserAssetCleanupServiceImpl implements UserAssetCleanupService {
     private final AvatarAssetRepository assets;
     private final AvatarWriteTx avatar;
     private final AssetCleanupWriteTx writes;
     private final FileStorage storage;private final vn.ishare.user.repository.UserAssetCleanupPlanRepository plans;

     public UserAssetCleanupServiceImpl(AvatarAssetRepository assets, AvatarWriteTx avatar, AssetCleanupWriteTx writes,
               FileStorage storage, vn.ishare.user.repository.UserAssetCleanupPlanRepository plans) {
          this.plans = plans;
          this.assets = assets;
          this.avatar = avatar;
          this.writes = writes;
          this.storage = storage;
     }

     public CleanupOutcome deleteAfterCommit(long id) {
          for (var asset : assets.findByCleanupPlanId(id)) {
               if (asset.getState().equals("RESERVED") || asset.getState().equals("DELETED"))
                    continue;
               try {
                    var claim = avatar.claim(asset.getId());
                    if (claim != null) {
                         storage.delete(claim.file());
                         avatar.ack(claim);
                    }
               } catch (RuntimeException failure) {
                    /* Retained per-key state allows manual repair. */}
          }
          return writes.finish(id) ? CleanupOutcome.DONE : CleanupOutcome.STORAGE_PENDING;
     }
 public java.util.List<PlanView> inventory(long after){return plans.inventory(Math.max(0,after),org.springframework.data.domain.PageRequest.of(0,50)).stream().map(plan->new PlanView(plan.getId(),plan.getUserId(),plan.isComplete(),plan.getLegacyFingerprint()!=null)).toList();}
}
