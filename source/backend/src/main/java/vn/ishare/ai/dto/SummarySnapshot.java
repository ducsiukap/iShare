package vn.ishare.ai.dto;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Immutable text snapshot captured before calling the AI provider outside DB transactions. */
public record SummarySnapshot(long postId, long textVersion, @Nullable String title, String plainBody) {

	public SummarySnapshot {
		Objects.requireNonNull(plainBody, "plainBody must not be null");
	}
}
