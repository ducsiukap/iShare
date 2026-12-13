package vn.ishare.group.mapper;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.group.dto.response.JoinDecisionView;
import vn.ishare.group.dto.response.JoinRequestPage;
import vn.ishare.group.dto.response.JoinRequestView;
import vn.ishare.group.entity.GroupJoinRequest;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupJoinRequestStatus;
import vn.ishare.group.spi.GroupUserPort.PresentedUser;

@Component
public class JoinReviewMapper {

	public JoinRequestPage page(
		List<GroupJoinRequest> rows,
		Map<Long, PresentedUser> presented,
		@Nullable String nextCursor) {
		List<JoinRequestView> items = rows.stream().map(r -> {
			long uid = r.getRequester() != null && r.getRequester().getId() != null ? r.getRequester().getId() : 0L;
			return new JoinRequestView(
				r.getId() != null ? r.getId() : 0L,
				presented.get(uid),
				r.getAnswer(),
				r.getStatus());
		}).toList();
		return new JoinRequestPage(items, nextCursor);
	}

	public JoinDecisionView approved(GroupJoinRequest request, GroupMember member) {
		return new JoinDecisionView(
			request.getId() != null ? request.getId() : 0L,
			GroupJoinRequestStatus.APPROVED,
			member.getId(),
			member.getJoinedAt());
	}

	public JoinDecisionView rejected(GroupJoinRequest request) {
		return new JoinDecisionView(
			request.getId() != null ? request.getId() : 0L,
			GroupJoinRequestStatus.REJECTED,
			null,
			null);
	}
}
