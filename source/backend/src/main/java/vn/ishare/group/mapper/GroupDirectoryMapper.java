package vn.ishare.group.mapper;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.group.dto.response.GroupCardView;
import vn.ishare.group.dto.response.GroupDirectoryPage;
import vn.ishare.group.entity.Group;
import vn.ishare.group.enums.GroupRole;

@Component
public class GroupDirectoryMapper {

	public GroupDirectoryPage page(
		List<Group> groups,
		Map<Long, Long> memberCounts,
		Map<Long, GroupRole> viewerRoles,
		@Nullable String nextCursor) {
		List<GroupCardView> items = groups.stream().map(g -> {
			long id = g.getId() != null ? g.getId() : 0L;
			return new GroupCardView(
				id,
				g.getName(),
				g.getDescription(),
				g.getPrivacy(),
				g.getModState(),
				g.getCreatedAt(),
				memberCounts.getOrDefault(id, 0L),
				viewerRoles.get(id));
		}).toList();
		return new GroupDirectoryPage(items, nextCursor);
	}
}
