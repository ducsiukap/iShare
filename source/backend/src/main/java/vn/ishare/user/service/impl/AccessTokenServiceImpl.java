package vn.ishare.user.service.impl;

import java.time.Instant;
import java.util.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import vn.ishare.common.config.properties.JwtProperties;
import vn.ishare.user.dto.internal.IssuedToken;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.service.interfaces.AccessTokenService;

@Service
public class AccessTokenServiceImpl implements AccessTokenService {
    private final JwtEncoder encoder;
    private final JwtProperties properties;
    public AccessTokenServiceImpl(JwtEncoder encoder, JwtProperties properties) { this.encoder=encoder; this.properties=properties; }
    @Override public IssuedToken issue(long userId, UserRole role, long sid, Instant now) {
        if (userId <= 0 || sid <= 0) throw new IllegalArgumentException("Positive token identity required");
        Objects.requireNonNull(role); Objects.requireNonNull(now);
        Instant issued=now.truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        Instant expires = issued.plus(properties.accessTokenTtl());
        var claims=JwtClaimsSet.builder().issuer(properties.issuer()).audience(List.of(properties.audience()))
            .subject(Long.toString(userId)).issuedAt(issued).expiresAt(expires).id(UUID.randomUUID().toString())
            .claim("sid",sid).claim("roles",List.of(role.name())).build();
        String raw=encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
        return new IssuedToken(raw,expires);
    }
}
