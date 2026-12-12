package vn.ishare.post.dto.response;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record CommentView(
	long id,
	long postId,
	@Nullable Long parentCommentId,
	@Nullable Long repliedToId,
	@Nullable String repliedToAuthorName,
	@Nullable String content,
	AuthorView author,
	boolean isPostAuthor,
	boolean own,
	boolean deleted,
	boolean removed,
	boolean edited,
	long upvotes,
	boolean upvoted,
	Instant publishedAt,
	@Nullable Instant editedAt,
	List<CommentView> replies
) {}
