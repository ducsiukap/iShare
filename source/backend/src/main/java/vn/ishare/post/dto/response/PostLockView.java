package vn.ishare.post.dto.response;

import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.enums.LockLevel;
import vn.ishare.post.enums.LockedBy;

public record PostLockView(
	long id,
	LockLevel lockLevel,
	@Nullable LockedBy lockedBy,
	List<LockLevel> allowedActions
) {}
