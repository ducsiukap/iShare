package vn.ishare.user.dto.response;

import java.time.Instant;

/**
 * Token response for issuance/rotation only; keep secrets out of incidental
 * diagnostics.
 */
public record AuthView(String accessToken, Instant accessExpiresAt, String refreshToken,
        Instant refreshExpiresAt, SessionUser user, AccessView access) {
    @Override
    public String toString() {
        return "AuthView[tokens=REDACTED]";
    }
}
