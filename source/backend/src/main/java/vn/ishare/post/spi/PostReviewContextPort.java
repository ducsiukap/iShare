package vn.ishare.post.spi;

/** SPI for verifying contextual read-only review grants owned by administration/notification. */
public interface PostReviewContextPort {

	OptionalGrant authorizePostReview(long actorId, String contextType, long contextId, long postId);

	OptionalGrant authorizeCommentReview(long actorId, String contextType, long contextId, long commentId);

	record OptionalGrant(boolean allowed, boolean canRevealDeactivatedAuthor) {
		public static OptionalGrant denied() {
			return new OptionalGrant(false, false);
		}
	}
}
