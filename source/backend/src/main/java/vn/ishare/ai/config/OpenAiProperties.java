package vn.ishare.ai.config;

import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed configuration properties for OpenAI / Gemini OpenAI-compatible provider integration. */
@ConfigurationProperties(prefix = "app.integrations.openai")
public record OpenAiProperties(
	@Nullable String apiKey,
	@Nullable String baseUrl,
	@Nullable String moderationModel,
	@Nullable String moderationMode,
	@Nullable String embeddingModel,
	int embeddingDimensions,
	@Nullable String topicModel,
	@Nullable String summaryModel,
	int sdkMaxRetries,
	Duration moderationTimeout,
	Duration embeddingTimeout,
	Duration generationTimeout
) {

	public OpenAiProperties {
		if (sdkMaxRetries != 0) {
			throw new IllegalArgumentException("sdkMaxRetries must be 0 so AI retry budget has a single owner");
		}
		if (embeddingDimensions != 1536) {
			throw new IllegalArgumentException("embeddingDimensions must be 1536 to match vector(1536) schema");
		}
		validateTimeout(moderationTimeout, "moderationTimeout");
		validateTimeout(embeddingTimeout, "embeddingTimeout");
		validateTimeout(generationTimeout, "generationTimeout");
	}

	private static void validateTimeout(Duration value, String name) {
		if (value == null || value.isZero() || value.isNegative()) {
			throw new IllegalArgumentException(name + " must be positive");
		}
	}

	@Override
	public String toString() {
		return "OpenAiProperties[baseUrl=" + baseUrl
			+ ", moderationMode=" + moderationMode
			+ ", embeddingDimensions=" + embeddingDimensions
			+ ", sdkMaxRetries=" + sdkMaxRetries + "]";
	}
}
