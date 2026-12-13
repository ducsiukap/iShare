package vn.ishare.post.service.interfaces;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.post.entity.Post;

public interface PostModerationService {

	Post openGroupQueuePost(long groupId, long postId, long viewerMemberId, long expectedReviewVersion, Instant now);

	Post claimGroupPost(long groupId, long postId, GroupMember claimerMember, boolean isGroupMod, long expectedReviewVersion, Instant now);

	Post approveGroupPost(long groupId, long postId, long holderMemberId, long expectedReviewVersion, long expectedHoldVersion, Instant now);

	Post rejectGroupPost(long groupId, long postId, long holderMemberId, long expectedReviewVersion, long expectedHoldVersion, String reason, Instant now);

	List<Long> findDueGroupHoldIds(Instant cutoff, int limit);

	void expireGroupHold(long postId, Instant now);

	Optional<AppealContext> prepareAcceptedAiAppeal(long postId, Instant expectedRejectedAt);

	Post enqueueFromAppeal(long postId, Instant now);

	Post publishFromAppeal(long postId, Instant now);

	RemovalOutcome removeFromGroup(long groupId, String targetType, long targetId, long parentPostId);

	record AppealContext(Post post, long authorId, @Nullable Long groupId, boolean isAuthorAdmin) {}

	record RemovalOutcome(boolean changed, @Nullable Post post, long authorId) {}
}
