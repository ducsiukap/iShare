package vn.ishare.post.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.CommentReviewView;
import vn.ishare.post.dto.response.PostReviewView;

public interface PostReviewService {

	PostReviewView getPostReview(@Nullable CurrentUser actor, long postId, String contextType, long contextId);

	CommentReviewView getCommentReview(@Nullable CurrentUser actor, long commentId, String contextType, long contextId);
}
