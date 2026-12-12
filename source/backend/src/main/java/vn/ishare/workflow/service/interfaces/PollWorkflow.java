package vn.ishare.workflow.service.interfaces;

import java.time.Instant;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.PollView;

public interface PollWorkflow {

	PollView changeDeadline(CurrentUser actor, long postId, Instant expiresAt);

	PollView closeNow(CurrentUser actor, long postId);

	PollView appendOption(CurrentUser actor, long postId, String label);

	int closeDuePollsTick();
}
