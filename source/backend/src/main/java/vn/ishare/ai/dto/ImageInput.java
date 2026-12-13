package vn.ishare.ai.dto;

import java.util.Objects;

/** Allowlisted image reference passed to multimodal moderation. */
public record ImageInput(String url) {

	public ImageInput {
		Objects.requireNonNull(url, "url must not be null");
		if (url.isBlank()) {
			throw new IllegalArgumentException("url must not be blank");
		}
	}
}
