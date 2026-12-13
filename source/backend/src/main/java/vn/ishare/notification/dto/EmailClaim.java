package vn.ishare.notification.dto;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.ishare.notification.enums.EmailEventType;

public record EmailClaim(
	long id,
	UUID claimToken,
	int attemptNumber,
	long recipientId,
	EmailEventType type,
	Instant occurredAt,
	@Nullable Instant lifecycleCycle,
	@Nullable String appealLink
) {
	public int number() {
		return attemptNumber;
	}
}
