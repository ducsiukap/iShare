package vn.ishare.common.config.properties;

import jakarta.validation.constraints.NotNull;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.frontend")
public record FrontendProperties(@NotNull URI baseUrl) {
}
