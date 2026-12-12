package vn.ishare.chat.dto.internal;

import java.util.List;

/** Outcome of {@code markRead}: whether the marker moved and who must be told after commit. */
public record ReadMarkResult(boolean advanced, long lastReadMessageId, List<Long> activeMemberIds) {
	public ReadMarkResult {
		activeMemberIds = List.copyOf(activeMemberIds);
	}
}
