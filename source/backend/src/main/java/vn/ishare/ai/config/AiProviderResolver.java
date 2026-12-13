package vn.ishare.ai.config;

import java.util.Locale;
import org.jspecify.annotations.Nullable;
import vn.ishare.ai.enums.AiProviderType;
import vn.ishare.ai.enums.ModerationMode;

/**
 * Resolves effective provider URL, models, and moderation mode from explicit configuration
 * or API key prefix auto-detection (OpenAI vs Gemini). Explicit non-'auto' values always win.
 */
public final class AiProviderResolver {

	public static final String OPENAI_BASE_URL = "https://api.openai.com/v1";
	public static final String GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/openai/";

	private AiProviderResolver() {}

	public static ResolvedAiProviderConfig resolve(OpenAiProperties props) {
		String apiKey = props.apiKey() == null ? "" : props.apiKey().trim();
		AiProviderType detected = detectProvider(apiKey, props.baseUrl());

		boolean isGemini = detected == AiProviderType.GEMINI;
		String baseUrl = choose(props.baseUrl(), isGemini ? GEMINI_BASE_URL : OPENAI_BASE_URL);
		String moderationModel = choose(props.moderationModel(), isGemini ? "gemini-3.5-flash-lite" : "omni-moderation-latest");
		String embeddingModel = choose(props.embeddingModel(), isGemini ? "gemini-embedding-001" : "text-embedding-3-small");
		String topicModel = choose(props.topicModel(), isGemini ? "gemini-3.5-flash-lite" : "gpt-4o-mini");
		String summaryModel = choose(props.summaryModel(), isGemini ? "gemini-3.5-flash-lite" : "gpt-4o-mini");
		ModerationMode moderationMode = resolveModerationMode(props.moderationMode(), detected);

		return new ResolvedAiProviderConfig(
			detected,
			apiKey,
			baseUrl,
			moderationModel,
			moderationMode,
			embeddingModel,
			props.embeddingDimensions(),
			topicModel,
			summaryModel,
			props.sdkMaxRetries()
		);
	}

	private static AiProviderType detectProvider(String apiKey, @Nullable String configuredBaseUrl) {
		if (!isAuto(configuredBaseUrl)) {
			String lowerUrl = configuredBaseUrl.trim().toLowerCase(Locale.ROOT);
			if (lowerUrl.contains("generativelanguage.googleapis.com")) {
				return AiProviderType.GEMINI;
			}
			if (lowerUrl.contains("api.openai.com")) {
				return AiProviderType.OPENAI;
			}
			return AiProviderType.CUSTOM;
		}
		if (apiKey.startsWith("AIza") || apiKey.startsWith("AQ.")) {
			return AiProviderType.GEMINI;
		}
		return AiProviderType.OPENAI;
	}

	private static ModerationMode resolveModerationMode(@Nullable String configuredMode, AiProviderType providerType) {
		if (!isAuto(configuredMode)) {
			String normalized = configuredMode.trim().toUpperCase(Locale.ROOT).replace('-', '_');
			return ModerationMode.valueOf(normalized);
		}
		return providerType == AiProviderType.OPENAI ? ModerationMode.MODERATIONS_API : ModerationMode.CHAT_JSON;
	}

	private static String choose(@Nullable String configured, String fallback) {
		return isAuto(configured) ? fallback : configured.trim();
	}

	private static boolean isAuto(@Nullable String value) {
		return value == null || value.isBlank() || "auto".equalsIgnoreCase(value.trim());
	}
}
