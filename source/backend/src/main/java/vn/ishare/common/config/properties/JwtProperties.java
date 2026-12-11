package vn.ishare.common.config.properties;

import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Base64 key material; never include the secret in diagnostic output. */
@ConfigurationProperties("app.security.jwt")
public record JwtProperties(String issuer, String audience, String secret, Duration accessTokenTtl, Duration refreshTokenTtl) {
    public JwtProperties {
        if (issuer == null || issuer.isBlank() || audience == null || audience.isBlank())
            throw new IllegalArgumentException("JWT issuer and audience required");
        try {
            if (secret == null || Base64.getDecoder().decode(secret).length < 32)
                throw new IllegalArgumentException();
        } catch (IllegalArgumentException invalidKey) { throw new IllegalArgumentException("JWT requires a Base64 key of at least 32 bytes"); }
        if (!Duration.ofHours(1).equals(accessTokenTtl) || !Duration.ofDays(30).equals(refreshTokenTtl))
            throw new IllegalArgumentException("JWT access/refresh lifetimes must be 1 hour/30 days");
    }
    public SecretKey secretKey() { return new SecretKeySpec(Base64.getDecoder().decode(secret),"HmacSHA256"); }
    @Override public String toString() { return "JwtProperties[key=REDACTED]"; }
}
