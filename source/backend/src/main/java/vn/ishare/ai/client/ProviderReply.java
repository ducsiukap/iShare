package vn.ishare.ai.client;

import java.time.Instant;
import java.util.Objects;

/** Raw provider response envelope returned from a single outbound attempt. */
public record ProviderReply(String raw, Instant receivedAt) {

	public ProviderReply {
		Objects.requireNonNull(raw, "raw must not be null");
		Objects.requireNonNull(receivedAt, "receivedAt must not be null");
	}
}
