package vn.ishare.post.service.interfaces;

import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.PostDetailView;
import vn.ishare.post.entity.Post;

public interface PostQueryService {

	PostDetailView getDetail(long postId, @Nullable CurrentUser viewer);

	PostReadSnapshot requireNormalRead(long postId, @Nullable CurrentUser viewer);

	/** Rechecks normal read access under the group and post locks in the caller's transaction. */
	PostReadSnapshot requireNormalReadForUpdate(long postId, CurrentUser viewer);

	GroupPostPage groupPage(@Nullable CurrentUser viewer, long groupId, @Nullable String cursor, int limit);

	GroupQueueQueryPage groupQueuePage(long groupId, @Nullable String cursor, int limit);

	ContentRemovalHeader contentRemovalHeader(long groupId, String targetType, long targetId);

	record PostReadSnapshot(Post post, boolean isAuthor, boolean canRevealAnonymous) {}

	record GroupPostPage(List<PostDetailView> items, @Nullable String nextCursor) {}

	record GroupQueueQueryPage(List<Post> items, @Nullable String nextCursor) {}

	record ContentRemovalHeader(
		long groupId,
		long authorUserId,
		long parentPostId,
		String targetType,
		long targetId
	) {}
}
