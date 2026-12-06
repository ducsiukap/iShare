package vn.ishare.common.config.properties;

import jakarta.validation.constraints.Positive;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** Empty credentials disable adapter operations; partial credentials are a configuration error. */
@Validated
@ConfigurationProperties("app.integrations.cloudinary")
public record CloudinaryProperties(String cloudName, String apiKey, String apiSecret, String folder,
	@DefaultValue("30") @Positive int timeoutSeconds) {

	public CloudinaryProperties {
		if (hasText(cloudName) || hasText(apiKey) || hasText(apiSecret)) {
			List<String> missing = new ArrayList<>();
			if (!hasText(cloudName)) missing.add("app.integrations.cloudinary.cloud-name");
			if (!hasText(apiKey)) missing.add("app.integrations.cloudinary.api-key");
			if (!hasText(apiSecret)) missing.add("app.integrations.cloudinary.api-secret");
			if (!missing.isEmpty()) {
				throw new IllegalArgumentException("Missing Cloudinary properties: " + String.join(", ", missing));
			}
		}
	}

	public boolean isConfigured() {
		return hasText(cloudName) && hasText(apiKey) && hasText(apiSecret);
	}

	private static boolean hasText(String value) {
		return value != null && !value.isBlank();
	}

	@Override
	public String toString() {
		return "CloudinaryProperties[credentials=REDACTED]";
	}
}
