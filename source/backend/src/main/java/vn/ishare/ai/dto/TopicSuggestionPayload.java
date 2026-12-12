package vn.ishare.ai.dto;

import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Input payload for TOPIC_SUGGESTION (title, plain body, and current catalog names). */
public record TopicSuggestionPayload(
	@Nullable String title,
	String plainBody,
	List<String> catalogNames
) {

	public TopicSuggestionPayload {
		Objects.requireNonNull(plainBody, "plainBody must not be null");
		catalogNames = catalogNames == null ? List.of() : List.copyOf(catalogNames);
	}
}
