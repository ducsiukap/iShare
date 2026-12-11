package vn.ishare.user.dto.internal;

import java.time.Instant;

public record IssuedToken(String value, Instant expiresAt) {
    @Override
    public String toString() {
        return "IssuedToken[value=REDACTED]";
    }
}
