package vn.ishare.user.dto.response;

import java.time.Instant;

public record VerificationView(String email, Instant sentAt, Instant nextResendAt, String delivery) {
    @Override
    public String toString() {
        return "VerificationView[redacted]";
    }
}
