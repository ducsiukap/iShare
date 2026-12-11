package vn.ishare.common.config;

import java.time.Clock;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import vn.ishare.common.config.properties.JwtProperties;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfiguration {
    @Bean public JwtEncoder jwtEncoder(JwtProperties properties) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(properties.secretKey()));
    }
    @Bean public JwtDecoder jwtDecoder(JwtProperties properties, Clock clock) {
        var decoder = NimbusJwtDecoder.withSecretKey(properties.secretKey()).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(jwt -> {
            try {
                var now = clock.instant();
                if (!properties.issuer().equals(jwt.getClaimAsString("iss")) || !jwt.getAudience().contains(properties.audience())
                        || jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(now)
                        || jwt.getIssuedAt() == null || jwt.getIssuedAt().isAfter(now)
                        || !jwt.getExpiresAt().isAfter(jwt.getIssuedAt())
                        || jwt.getNotBefore() != null && jwt.getNotBefore().isAfter(now)) return invalid();
                positiveId(jwt.getSubject());
                positiveId(String.valueOf(jwt.getClaims().get("sid")));
                return OAuth2TokenValidatorResult.success();
            } catch (RuntimeException invalidClaims) { return invalid(); }
        });
        return decoder;
    }
    private static OAuth2TokenValidatorResult invalid() {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token","Invalid access token",null));
    }
    public static long positiveId(String raw) {
        if (raw == null || !raw.matches("[1-9][0-9]*")) throw new IllegalArgumentException("Invalid token identity");
        return Long.parseLong(raw);
    }
}
