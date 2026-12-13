package vn.ishare.notification.dto;

import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import vn.ishare.notification.enums.EmailEventType;
import vn.ishare.user.entity.User;

public record EmailQueueCommand(
	EmailEventType eventType,
	User recipient,
	Instant queuedAt,
	@Nullable String appealLink,
	@Nullable Instant lifecycleCycle
) {
	public EmailQueueCommand {
		Objects.requireNonNull(eventType, "eventType must not be null");
		Objects.requireNonNull(recipient, "recipient must not be null");
		Objects.requireNonNull(queuedAt, "queuedAt must not be null");
	}
}
