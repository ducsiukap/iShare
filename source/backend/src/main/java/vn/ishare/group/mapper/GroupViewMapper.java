package vn.ishare.group.mapper;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.group.dto.response.GroupView;
import vn.ishare.group.entity.Group;
import vn.ishare.group.enums.GroupAction;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.post.service.interfaces.PostQueryService.GroupPostPage;

@Component
public class GroupViewMapper {

	public GroupView map(
		Group group,
		@Nullable GroupRole viewerRole,
		GroupPostPage postPage,
		List<GroupAction> allowedActions) {
		long id = group.getId() != null ? group.getId() : 0L;
		return new GroupView(
			id,
			group.getName(),
			group.getDescription(),
			group.getPrivacy(),
			group.getModState(),
			group.isPreApprovalOn(),
			group.isAnonymousOn(),
			viewerRole,
			postPage.items(),
			postPage.nextCursor(),
			allowedActions);
	}
}
