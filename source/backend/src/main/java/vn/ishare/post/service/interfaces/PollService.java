package vn.ishare.post.service.interfaces;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.PollView;
import vn.ishare.post.entity.Post;

public interface PollService {

	PollMutationResult changeDeadline(CurrentUser actor, long postId, Instant expiresAt);

	PollMutationResult closeNow(CurrentUser actor, long postId);

	PollView appendOption(CurrentUser actor, long postId, String label);

	@Nullable PollCloseResult closeDuePoll(long postId);

	record PollMutationResult(
		PollView view,
		boolean closedNow,
		Post post,
		List<Long> recipientIds,
		Instant occurredAt
	) {}

	record PollCloseResult(
		Post post,
		List<Long> recipientIds,
		Instant occurredAt
	) {}
}
