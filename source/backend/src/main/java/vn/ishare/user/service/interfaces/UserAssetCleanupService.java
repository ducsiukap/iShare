package vn.ishare.user.service.interfaces;

public interface UserAssetCleanupService {
     enum CleanupOutcome {
          DONE, STORAGE_PENDING
     }

     CleanupOutcome deleteAfterCommit(long planId);
 record PlanView(long id,long userId,boolean complete,boolean legacyNeedsReview) {}
 java.util.List<PlanView> inventory(long after);
}
