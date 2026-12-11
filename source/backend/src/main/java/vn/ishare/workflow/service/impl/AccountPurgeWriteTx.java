package vn.ishare.workflow.service.impl;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.user.service.interfaces.UserLifecycleService;
import vn.ishare.user.service.interfaces.UserAssetCleanupPlanService;
import vn.ishare.group.service.interfaces.GroupAccountLifecycleService;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.interaction.service.interfaces.InteractionErasureService;
import vn.ishare.post.service.interfaces.PostErasureService;
import vn.ishare.topic.service.interfaces.TopicFeedbackService;
@Service
public class AccountPurgeWriteTx {
 public record Committed(long userId,long planId,List<Long> oldSids,List<vn.ishare.notification.dto.OwnerTransferredNotice> notices){public Committed{oldSids=List.copyOf(oldSids);notices=List.copyOf(notices);}}
 private final UserLifecycleService users;private final UserAssetCleanupPlanService assets;private final InteractionErasureService interactions;private final PostErasureService posts;private final TopicFeedbackService topics;private final GroupAccountLifecycleService groups;private final NotificationService notices;
 public AccountPurgeWriteTx(UserLifecycleService users,UserAssetCleanupPlanService assets,InteractionErasureService interactions,PostErasureService posts,TopicFeedbackService topics,GroupAccountLifecycleService groups,NotificationService notices){this.users=users;this.assets=assets;this.interactions=interactions;this.posts=posts;this.topics=topics;this.groups=groups;this.notices=notices;}
 @Transactional public Committed purge(long id,Instant cycle){
  if(users.preparePurge(id,cycle).isEmpty())return null;
  var receipts=notices.ownerTransferred(groups.onDeactivated(id,cycle),cycle);
  long plan=assets.stage(id);interactions.eraseFollowsAndBookmarks(id);posts.anonymizeGivenUpvotes(id);topics.anonymizeFeedback(id,posts.authoredPostIds(id));var old=users.eraseOwnedData(id);return new Committed(id,plan,old,receipts);
 }
}
