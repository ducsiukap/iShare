package vn.ishare.post.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.enums.CommentModState;

public record CommentReviewView(
	long id,
	long postId,
	@Nullable Long parentCommentId,
	@Nullable String content,
	boolean deleted,
	boolean removed,
	CommentModState modState,
	boolean readOnly,
	AuthorView author,
	Instant publishedAt,
	@Nullable Instant editedAt
) {}
