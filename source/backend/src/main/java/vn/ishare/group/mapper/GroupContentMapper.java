package vn.ishare.group.mapper;

import org.springframework.stereotype.Component;
import vn.ishare.group.dto.response.GroupContentRemovalView;

@Component
public class GroupContentMapper {

	public GroupContentRemovalView removed(long groupId, String targetType, long targetId, boolean changed) {
		return new GroupContentRemovalView(groupId, targetType.toUpperCase(), targetId, true, changed);
	}
}
