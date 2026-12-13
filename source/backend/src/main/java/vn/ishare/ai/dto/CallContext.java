package vn.ishare.ai.dto;

import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.ishare.ai.enums.ProviderOperation;
import vn.ishare.ai.enums.RetryOwner;

/** Execution context for synchronous (INLINE) logical AI calls. */
public record CallContext(
	UUID logicalCallId,
	RetryOwner retryOwner,
	ProviderOperation operation,
	@Nullable Long inputVersion
) {

	public CallContext {
		Objects.requireNonNull(logicalCallId, "logicalCallId must not be null");
		Objects.requireNonNull(retryOwner, "retryOwner must not be null");
		Objects.requireNonNull(operation, "operation must not be null");
	}

	public static CallContext inline(ProviderOperation operation, @Nullable Long inputVersion) {
		return new CallContext(UUID.randomUUID(), RetryOwner.INLINE, operation, inputVersion);
	}

	public static CallContext inline(UUID logicalCallId, ProviderOperation operation, @Nullable Long inputVersion) {
		return new CallContext(logicalCallId, RetryOwner.INLINE, operation, inputVersion);
	}
}
