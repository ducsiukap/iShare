package vn.ishare.common.config.properties;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** JavaMail requires integer milliseconds, not Duration strings such as 5s. */
@Validated
@ConfigurationProperties("app.mail.timeouts")
public record SmtpTimeoutProperties(
	@DefaultValue("5000") @Positive int connectionTimeoutMs,
	@DefaultValue("5000") @Positive int readTimeoutMs,
	@DefaultValue("5000") @Positive int writeTimeoutMs) {}
