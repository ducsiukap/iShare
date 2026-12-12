package vn.ishare.ai.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.ishare.ai.client.OpenAiClient;
import vn.ishare.ai.client.ProviderException;

@Configuration
@EnableConfigurationProperties(OpenAiProperties.class)
public class AiConfiguration {

	@Bean
	public ResolvedAiProviderConfig resolvedAiProviderConfig(OpenAiProperties properties) {
		return AiProviderResolver.resolve(properties);
	}

	@Bean
	@ConditionalOnMissingBean(OpenAiClient.class)
	public OpenAiClient unconfiguredOpenAiClient() {
		return (operation, payload, timeout) -> {
			throw ProviderException.providerError("CLIENT_NOT_WIRED", "OpenAiClient implementation not yet registered");
		};
	}
}
