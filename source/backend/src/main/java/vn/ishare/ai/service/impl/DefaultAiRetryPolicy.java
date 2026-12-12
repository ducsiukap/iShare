package vn.ishare.ai.service.impl;

import java.time.Duration;
import org.springframework.stereotype.Component;
import vn.ishare.ai.config.OpenAiProperties;
import vn.ishare.ai.dto.AttemptOutcome;
import vn.ishare.ai.enums.AttemptStatus;
import vn.ishare.ai.enums.ProviderOperation;
import vn.ishare.ai.service.interfaces.AiRetryPolicy;

@Component
public class DefaultAiRetryPolicy implements AiRetryPolicy {

	private static final Duration RETRY_DELAY = Duration.ofSeconds(2);

	private final OpenAiProperties properties;

	public DefaultAiRetryPolicy(OpenAiProperties properties) {
		this.properties = properties;
	}

	@Override
	public Duration timeoutFor(ProviderOperation operation) {
		return switch (operation) {
			case MODERATION -> properties.moderationTimeout();
			case POST_EMBEDDING, QUERY_EMBEDDING -> properties.embeddingTimeout();
			case TOPIC_SUGGESTION, SUMMARY -> properties.generationTimeout();
		};
	}

	@Override
	public boolean canRetry(int attemptOrdinal, AttemptOutcome<?> outcome) {
		if (attemptOrdinal != 1) {
			return false;
		}
		return outcome.status() == AttemptStatus.PROVIDER_ERROR || outcome.status() == AttemptStatus.TIMEOUT;
	}

	@Override
	public Duration delayAfterFailure() {
		return RETRY_DELAY;
	}
}
