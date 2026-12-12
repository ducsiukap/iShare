package vn.ishare.post.service.interfaces;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.dto.MentionNotice;

public interface MentionService {

	record ContentTarget(@Nullable Long postId, @Nullable Long commentId) {
		public static ContentTarget forPost(long postId) {
			return new ContentTarget(postId, null);
		}

		public static ContentTarget forComment(long commentId) {
			return new ContentTarget(null, commentId);
		}
	}

	List<MentionNotice> syncAndNotify(
		ContentTarget target,
		@Nullable String contentJson,
		boolean isPubliclyVisible,
		CurrentUser actor,
		Instant now);
}
