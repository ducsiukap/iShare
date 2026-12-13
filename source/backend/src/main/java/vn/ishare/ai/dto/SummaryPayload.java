package vn.ishare.ai.dto;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Input payload for post SUMMARY generation. */
public record SummaryPayload(@Nullable String title, String plainBody) {

	public SummaryPayload {
		Objects.requireNonNull(plainBody, "plainBody must not be null");
	}
}
