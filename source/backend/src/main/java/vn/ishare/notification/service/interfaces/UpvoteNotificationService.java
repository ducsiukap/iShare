package vn.ishare.notification.service.interfaces;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.notification.dto.UpvoteOutcome;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.user.entity.User;

public interface UpvoteNotificationService {

	UpvoteOutcome recordUpvoteDelta(
		boolean isPost,
		@Nullable Post post,
		@Nullable Comment comment,
		User recipient,
		User giver,
		boolean added,
		Instant occurredAt);
}
