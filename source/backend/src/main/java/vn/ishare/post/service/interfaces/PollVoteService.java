package vn.ishare.post.service.interfaces;

import java.util.List;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.PollView;

public interface PollVoteService {

	PollView setVote(CurrentUser actor, long postId, List<Long> optionIds);
}
