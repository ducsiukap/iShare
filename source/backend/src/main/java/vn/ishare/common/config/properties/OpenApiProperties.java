package vn.ishare.common.config.properties;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Public documentation metadata only; never bind credentials or private environment data here. */
@Validated
@ConfigurationProperties("app.openapi")
public record OpenApiProperties(@NotBlank String title, @NotBlank String version, @NotBlank String description) {}
