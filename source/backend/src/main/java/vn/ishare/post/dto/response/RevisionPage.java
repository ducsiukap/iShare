package vn.ishare.post.dto.response;

import java.util.List;
import org.jspecify.annotations.Nullable;

public record RevisionPage(
	List<RevisionView> items,
	@Nullable String nextCursor
) {}
