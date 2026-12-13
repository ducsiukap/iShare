package vn.ishare.group.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.JoinDecisionView;
import vn.ishare.group.dto.response.JoinRequestPage;
import vn.ishare.group.entity.Group;
import vn.ishare.user.entity.User;

public interface JoinReviewService {

	JoinRequestPage listPending(@Nullable CurrentUser actor, long groupId, @Nullable String cursor);

	long requestRequesterId(@Nullable CurrentUser actor, long groupId, long requestId);

	ApproveTxResult approve(@Nullable CurrentUser actor, long groupId, long requestId, long plannedRequesterId);

	JoinDecisionView reject(@Nullable CurrentUser actor, long groupId, long requestId);

	record ApproveTxResult(
		JoinDecisionView view,
		Group group,
		User actorUser,
		User requesterUser
	) {}
}
