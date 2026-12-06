package vn.ishare.common.config.properties;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Sender metadata; spring.mail continues to configure the SMTP transport. */
@Validated
@ConfigurationProperties("app.mail")
public record MailSenderProperties(@NotBlank @Email String fromAddress, @NotBlank String fromName) {
}
