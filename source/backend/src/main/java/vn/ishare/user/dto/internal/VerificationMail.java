package vn.ishare.user.dto.internal;

import java.time.Instant;
import vn.ishare.user.dto.response.AuthView;

public record VerificationMail(String email, String rawToken, Instant sentAt, AuthView auth) {
    @Override
    public String toString() {
        return "VerificationMail[redacted]";
    }
}
