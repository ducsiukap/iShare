package vn.ishare.post.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.CommentThreadPage;
import vn.ishare.post.dto.response.CommentView;

public interface CommentService {

	CommentThreadPage listThreads(
		long postId,
		@Nullable CurrentUser viewer,
		@Nullable String sort,
		@Nullable String cursor,
		@Nullable Integer limit);

	CommentView create(CurrentUser actor, long postId, String content, @Nullable Long replyToCommentId);

	CommentView edit(CurrentUser actor, long commentId, String content);

	CommentView softDelete(CurrentUser actor, long commentId);
}
