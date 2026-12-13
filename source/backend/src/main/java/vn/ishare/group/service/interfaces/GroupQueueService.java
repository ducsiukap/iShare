package vn.ishare.group.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.GroupQueuePageView;
import vn.ishare.group.dto.response.QueueCommandView;
import vn.ishare.group.dto.response.QueuePostView;
import vn.ishare.group.entity.Group;
import vn.ishare.post.entity.Post;

public interface GroupQueueService {

	GroupQueuePageView list(@Nullable CurrentUser actor, long groupId, @Nullable String cursor);

	QueuePostView open(@Nullable CurrentUser actor, long groupId, long postId, long reviewVersion);

	QueueCommandView claim(@Nullable CurrentUser actor, long groupId, long postId, long reviewVersion);

	QueueDecisionResult approve(@Nullable CurrentUser actor, long groupId, long postId, long reviewVersion, long holdVersion);

	QueueDecisionResult reject(@Nullable CurrentUser actor, long groupId, long postId, long reviewVersion, long holdVersion, String reason);

	record QueueDecisionResult(
		QueueCommandView view,
		Group group,
		Post post
	) {}
}
