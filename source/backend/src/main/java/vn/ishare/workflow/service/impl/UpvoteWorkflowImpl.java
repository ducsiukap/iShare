package vn.ishare.workflow.service.impl;

import org.springframework.stereotype.Service;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.UpvoteView;
import vn.ishare.post.service.interfaces.UpvoteService;
import vn.ishare.workflow.service.interfaces.UpvoteWorkflow;

@Service
public class UpvoteWorkflowImpl implements UpvoteWorkflow {

	private final UpvoteService upvoteService;

	public UpvoteWorkflowImpl(UpvoteService upvoteService) {
		this.upvoteService = upvoteService;
	}

	@Override
	public UpvoteView setPostUpvote(CurrentUser actor, long postId, boolean active) {
		return upvoteService.setPostUpvote(actor, postId, active);
	}

	@Override
	public UpvoteView setCommentUpvote(CurrentUser actor, long commentId, boolean active) {
		return upvoteService.setCommentUpvote(actor, commentId, active);
	}
}
