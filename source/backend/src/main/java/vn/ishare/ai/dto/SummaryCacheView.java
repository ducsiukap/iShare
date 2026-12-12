package vn.ishare.ai.dto;

import java.time.Instant;
import java.util.Objects;

/** Internal cache view returned by SummaryService.lookup and SummaryService.store. */
public record SummaryCacheView(
	long postId,
	String summary,
	Instant createdAt,
	Instant expiresAt,
	long textVersion
) {

	public SummaryCacheView {
		Objects.requireNonNull(summary, "summary must not be null");
		Objects.requireNonNull(createdAt, "createdAt must not be null");
		Objects.requireNonNull(expiresAt, "expiresAt must not be null");
	}
}
