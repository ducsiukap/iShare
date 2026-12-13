package vn.ishare.group.mapper;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.group.dto.response.JoinBlockPage;
import vn.ishare.group.dto.response.JoinBlockRow;
import vn.ishare.group.dto.response.JoinBlockView;
import vn.ishare.group.entity.GroupJoinBlock;
import vn.ishare.group.spi.GroupUserPort.PresentedUser;

@Component
public class JoinBlockMapper {

	public JoinBlockPage page(
		List<GroupJoinBlock> rows,
		Map<Long, PresentedUser> presented,
		@Nullable String nextCursor) {
		List<JoinBlockRow> items = rows.stream().map(b -> {
			long uid = b.getBlockedUser() != null && b.getBlockedUser().getId() != null ? b.getBlockedUser().getId() : 0L;
			return new JoinBlockRow(b.getId() != null ? b.getId() : 0L, presented.get(uid));
		}).toList();
		return new JoinBlockPage(items, nextCursor);
	}

	public JoinBlockView state(long groupId, long userId, boolean blocked) {
		return new JoinBlockView(groupId, userId, blocked);
	}
}
