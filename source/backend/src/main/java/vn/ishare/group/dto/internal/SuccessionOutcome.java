package vn.ishare.group.dto.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.entity.Group;
import vn.ishare.user.entity.User;

public record SuccessionOutcome(List<GroupTransfer> transfers) {

	public enum Kind {
		TRANSFERRED,
		GROUP_DELETED,
		ALREADY_CHANGED,
		REQUIRES_DECISION
	}

	public record GroupTransfer(
		long groupId,
		Kind kind,
		@Nullable Group group,
		@Nullable User newOwner
	) {}
}
