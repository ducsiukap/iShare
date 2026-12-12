package vn.ishare.post.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.enums.PublishState;

public record PostLifecycleView(
	long id,
	PublishState publishState,
	@Nullable Instant restoreEndsAt,
	boolean isPermanentlyDeleted
) {}
