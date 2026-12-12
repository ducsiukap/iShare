package vn.ishare.workflow.service.interfaces;

import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.UpvoteView;

public interface UpvoteWorkflow {

	UpvoteView setPostUpvote(CurrentUser actor, long postId, boolean active);

	UpvoteView setCommentUpvote(CurrentUser actor, long commentId, boolean active);
}
