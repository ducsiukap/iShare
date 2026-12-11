package vn.ishare.user.dto.internal;

import java.time.Instant;

public record IssuedSession(long sid, String refreshToken, Instant refreshExpiresAt, IssuedToken accessToken) {
    @Override
    public String toString() {
        return "IssuedSession[sid=" + sid + ",tokens=REDACTED]";
    }
}
