package vn.ishare.ai.dto;

import java.util.Objects;
import java.util.UUID;

/** Generated summary text bound to the exact postId and textVersion snapshot. */
public record SummaryComputation(long postId, long textVersion, String summaryText, UUID callId) {

	public SummaryComputation {
		Objects.requireNonNull(summaryText, "summaryText must not be null");
		Objects.requireNonNull(callId, "callId must not be null");
		if (summaryText.isBlank()) {
			throw new IllegalArgumentException("summaryText must not be blank");
		}
	}
}
