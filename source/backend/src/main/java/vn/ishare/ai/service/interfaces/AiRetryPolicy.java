package vn.ishare.ai.service.interfaces;

import java.time.Duration;
import vn.ishare.ai.dto.AttemptOutcome;
import vn.ishare.ai.enums.ProviderOperation;

/** Timeout and retry budget policy shared across INLINE and CALLER-managed AI calls. */
public interface AiRetryPolicy {

	Duration timeoutFor(ProviderOperation operation);

	boolean canRetry(int attemptOrdinal, AttemptOutcome<?> outcome);

	Duration delayAfterFailure();
}
