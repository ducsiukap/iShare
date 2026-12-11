package vn.ishare.post.spi;

import java.time.Instant;
import java.util.List;

/** SPI for applying/reversing reward points owned by statistics within the same write transaction. */
public interface PostRewardPort {

	RewardReceipt applyUpvoteDelta(long targetId, boolean isPost, long recipientId, long giverId, boolean added, Instant now);

	int deductForPermanentPost(long postId, long authorId, long effectiveUpvoteCount, Instant now);

	int deductForDeletedComment(long commentId, long authorId, long effectiveUpvoteCount, Instant now);

	record RewardReceipt(int appliedDelta, List<Long> newlyEarnedBadgeIds) {
		public static RewardReceipt zero() {
			return new RewardReceipt(0, List.of());
		}
	}
}
