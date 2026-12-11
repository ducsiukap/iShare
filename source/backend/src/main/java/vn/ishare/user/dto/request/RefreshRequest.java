package vn.ishare.user.dto.request;

import jakarta.validation.constraints.*;

public record RefreshRequest(
        @NotBlank(message = "Token không được để trống") @Pattern(regexp = "[A-Za-z0-9_-]{43}", message = "Token không hợp lệ") String refreshToken) {
    @Override
    public String toString() {
        return "RefreshRequest[token=REDACTED]";
    }
}
