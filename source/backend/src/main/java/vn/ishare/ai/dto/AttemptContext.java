package vn.ishare.ai.dto;

import java.util.Objects;
import java.util.UUID;
import vn.ishare.ai.enums.ProviderOperation;
import vn.ishare.ai.enums.RetryOwner;

/** Execution context for caller-managed durable job attempts (1 attempt per reservation). */
public record AttemptContext(
	UUID logicalCallId,
	RetryOwner retryOwner,
	ProviderOperation operation,
	int attemptOrdinal,
	boolean reserved,
	int remaining
) {

	public AttemptContext {
		Objects.requireNonNull(logicalCallId, "logicalCallId must not be null");
		Objects.requireNonNull(retryOwner, "retryOwner must not be null");
		Objects.requireNonNull(operation, "operation must not be null");
		if (attemptOrdinal < 1 || attemptOrdinal > 2) {
			throw new IllegalArgumentException("attemptOrdinal must be 1 or 2");
		}
		if (remaining < 0 || remaining > 1) {
			throw new IllegalArgumentException("remaining must be 0 or 1");
		}
	}	

	public static AttemptContext callerManaged(
		UUID logicalCallId,
		ProviderOperation operation,
		int attemptOrdinal,
		boolean reserved,
		int remaining
	) {
		return new AttemptContext(logicalCallId, RetryOwner.CALLER, operation, attemptOrdinal, reserved, remaining);
	}
}
