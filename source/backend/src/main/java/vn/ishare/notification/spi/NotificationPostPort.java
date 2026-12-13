package vn.ishare.notification.spi;

import java.util.Optional;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;

/**
 * Port from notification (layer 7) to post (layer 4) for preference access,
 * comment parent post resolution, and target URL resolution (including owner-review).
 */
public interface NotificationPostPort {

	PostReference requirePreferenceAccess(@Nullable CurrentUser actor, long postId);

	Optional<Long> resolveParentPostIdForComment(long commentId);

	boolean canReceivePostContext(long postId, long recipientId);

	Optional<ResolvedTarget> resolvePostOrCommentTarget(
		@Nullable CurrentUser actor,
		long postId,
		@Nullable Long commentId,
		@Nullable String reviewContextType,
		@Nullable Long reviewContextId);

	enum TargetMode {
		NORMAL,
		OWNER_REVIEW
	}

	record PostReference(long postId) {}

	record ResolvedTarget(TargetMode mode, String url) {}
}
