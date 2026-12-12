package vn.ishare.ai.dto;

import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.ishare.ai.enums.LogicalStatus;

/** Aggregated outcome of a logical AI call across its retry budget. */
public record LogicalOutcome<T>(
	LogicalStatus status,
	@Nullable T value,
	@Nullable String raw,
	int attemptsUsed,
	UUID logicalCallId,
	@Nullable String errorCode
) {

	public LogicalOutcome {
		Objects.requireNonNull(status, "status must not be null");
		Objects.requireNonNull(logicalCallId, "logicalCallId must not be null");
		if (attemptsUsed < 0 || attemptsUsed > 2) {
			throw new IllegalArgumentException("attemptsUsed must be between 0 and 2");
		}
	}

	public static <T> LogicalOutcome<T> success(T value, @Nullable String raw, int attemptsUsed, UUID logicalCallId) {
		return new LogicalOutcome<>(LogicalStatus.SUCCESS, value, raw, attemptsUsed, logicalCallId, null);
	}

	public static <T> LogicalOutcome<T> aiOff(int attemptsUsed, UUID logicalCallId) {
		return new LogicalOutcome<>(LogicalStatus.AI_OFF, null, null, attemptsUsed, logicalCallId, null);
	}

	public static <T> LogicalOutcome<T> failed(@Nullable String raw, int attemptsUsed, UUID logicalCallId, @Nullable String errorCode) {
		return new LogicalOutcome<>(LogicalStatus.FAILED, null, raw, attemptsUsed, logicalCallId, errorCode);
	}

	public static <T> LogicalOutcome<T> invalidOutput(@Nullable String raw, int attemptsUsed, UUID logicalCallId, @Nullable String errorCode) {
		return new LogicalOutcome<>(LogicalStatus.INVALID_OUTPUT, null, raw, attemptsUsed, logicalCallId, errorCode);
	}
}
