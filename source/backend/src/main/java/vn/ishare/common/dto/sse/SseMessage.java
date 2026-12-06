package vn.ishare.common.dto.sse;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Internal event contract. Render type as the SSE event field and only data as JSON.
 * Owners supply DTOs, never JPA entities; null data may signal a refresh of owner data.
 * This record does not deep-copy a mutable payload. Delivery must encode a snapshot before enqueueing.
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record SseMessage<T>(String type, @Nullable T data) {
	private static final Pattern EVENT_NAME = Pattern.compile("[A-Za-z][A-Za-z0-9._-]*");

	public SseMessage {
		if (type == null || !EVENT_NAME.matcher(type).matches()) {
			throw new IllegalArgumentException("SSE event name must start with an ASCII letter and contain only letters, digits, dot, underscore or hyphen");
		}
	}
}
