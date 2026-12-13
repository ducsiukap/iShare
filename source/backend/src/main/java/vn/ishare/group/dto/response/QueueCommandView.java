package vn.ishare.group.dto.response;

import org.jspecify.annotations.Nullable;
import vn.ishare.post.enums.PublishState;

public record QueueCommandView(
	long postId,
	PublishState publishState,
	@Nullable HolderView holder,
	long reviewVersion,
	long holdVersion
) {}
