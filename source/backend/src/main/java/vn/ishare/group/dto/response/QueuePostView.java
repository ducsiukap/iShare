package vn.ishare.group.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.enums.PublishState;

public record QueuePostView(
	long postId,
	@Nullable String title,
	@Nullable String content,
	boolean isAnonymous,
	PublishState publishState,
	@Nullable HolderView holder,
	long reviewVersion,
	long holdVersion,
	boolean canDecide,
	Instant createdAt
) {}
