package vn.ishare.user.dto.response;

import java.time.Instant;

public record RegistrationView(String email, Instant sentAt, Instant nextResendAt, String delivery, AuthView auth) {
    @Override
    public String toString() {
        return "RegistrationView[redacted]";
    }
}
