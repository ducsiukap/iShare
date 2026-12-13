package vn.ishare.ai.config;

import java.util.Objects;
import org.jspecify.annotations.Nullable;
import vn.ishare.ai.enums.AiProviderType;
import vn.ishare.ai.enums.ModerationMode;

/** Effective AI provider configuration resolved from explicit overrides and API key auto-detection. */
public record ResolvedAiProviderConfig(
	AiProviderType providerType,
	String apiKey,
	String baseUrl,
	String moderationModel,
	ModerationMode moderationMode,
	String embeddingModel,
	int embeddingDimensions,
	String topicModel,
	String summaryModel,
	int sdkMaxRetries
) {

	public ResolvedAiProviderConfig {
		Objects.requireNonNull(providerType, "providerType must not be null");
		apiKey = apiKey == null ? "" : apiKey;
		Objects.requireNonNull(baseUrl, "baseUrl must not be null");
		Objects.requireNonNull(moderationModel, "moderationModel must not be null");
		Objects.requireNonNull(moderationMode, "moderationMode must not be null");
		Objects.requireNonNull(embeddingModel, "embeddingModel must not be null");
		Objects.requireNonNull(topicModel, "topicModel must not be null");
		Objects.requireNonNull(summaryModel, "summaryModel must not be null");
	}

	@Override
	public String toString() {
		return "ResolvedAiProviderConfig[providerType=" + providerType
			+ ", baseUrl=" + baseUrl
			+ ", moderationModel=" + moderationModel
			+ ", moderationMode=" + moderationMode
			+ ", embeddingModel=" + embeddingModel
			+ ", embeddingDimensions=" + embeddingDimensions
			+ ", topicModel=" + topicModel
			+ ", summaryModel=" + summaryModel
			+ ", sdkMaxRetries=" + sdkMaxRetries + "]";
	}
}
