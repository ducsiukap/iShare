package vn.ishare.group.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.GroupContentRemovalView;
import vn.ishare.group.entity.Group;
import vn.ishare.post.entity.Post;
import vn.ishare.user.entity.User;

public interface GroupContentService {

	RemovalTxResult removeContent(@Nullable CurrentUser actor, long groupId, String targetType, long targetId);

	record RemovalTxResult(
		GroupContentRemovalView view,
		boolean changed,
		Group group,
		Post post,
		User actorUser,
		User authorUser
	) {}
}
