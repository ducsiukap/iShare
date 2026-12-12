package vn.ishare.post.dto.response;

import java.util.List;
import org.jspecify.annotations.Nullable;

public record CommentThreadPage(
	List<CommentView> items,
	@Nullable String nextCursor
) {}
