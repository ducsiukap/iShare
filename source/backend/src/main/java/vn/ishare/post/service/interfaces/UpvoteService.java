package vn.ishare.post.service.interfaces;

import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.UpvoteView;

public interface UpvoteService {

	UpvoteView setPostUpvote(CurrentUser actor, long postId, boolean active);

	UpvoteView setCommentUpvote(CurrentUser actor, long commentId, boolean active);
}
