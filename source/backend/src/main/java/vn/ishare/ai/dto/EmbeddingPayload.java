package vn.ishare.ai.dto;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Text-only payload for POST_EMBEDDING and QUERY_EMBEDDING operations. */
public record EmbeddingPayload(@Nullable String title, String plainBody) {

	public EmbeddingPayload {
		Objects.requireNonNull(plainBody, "plainBody must not be null");
	}
}
