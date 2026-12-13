package vn.ishare.group.service.interfaces;

import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.request.JoinRequest;
import vn.ishare.group.dto.response.JoinOptions;
import vn.ishare.group.dto.response.JoinOutcome;
import vn.ishare.group.entity.Group;
import vn.ishare.user.entity.User;

public interface JoinService {

	JoinOptions options(@Nullable CurrentUser actor, long groupId);

	List<Long> planJoinModerators(@Nullable CurrentUser actor, long groupId);

	JoinTxResult join(@Nullable CurrentUser actor, long groupId, JoinRequest request, List<Long> plannedModIds);

	JoinOutcome withdraw(@Nullable CurrentUser actor, long groupId, long requestId);

	record JoinTxResult(
		JoinOutcome outcome,
		Group group,
		User actorUser,
		List<User> moderatorRecipients
	) {}
}
