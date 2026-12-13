package vn.ishare.group.dto.response;

import java.util.List;
import org.jspecify.annotations.Nullable;

public record GroupQueuePageView(
	List<QueuePostView> items,
	@Nullable String nextCursor
) {}
