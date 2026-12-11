package vn.ishare.user.dto.request;

import jakarta.validation.constraints.*;

public record VerifyEmailRequest(@NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{43}") String token,
        @NotBlank String device) {
    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void rejectUnknown(String key, tools.jackson.databind.JsonNode value) {
        throw new IllegalArgumentException("Trường không được hỗ trợ");
    }

    @Override
    public String toString() {
        return "VerifyEmailRequest[redacted]";
    }
}
