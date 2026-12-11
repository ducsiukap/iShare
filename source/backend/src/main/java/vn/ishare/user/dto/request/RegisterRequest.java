package vn.ishare.user.dto.request;

import jakarta.validation.constraints.*;
import java.util.Locale;
import com.fasterxml.jackson.annotation.*;
import tools.jackson.databind.JsonNode;

public record RegisterRequest(@NotBlank @Email String email, @NotNull String password, @NotNull String repeatPassword,
        @NotNull @Positive Long policyVersionId, @AssertTrue boolean policyAccepted, @NotBlank String device) {
    public RegisterRequest {
        if (email != null)
            email = email.strip().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static RegisterRequest fromJson(@JsonProperty("email") String email,
            @JsonProperty("password") String password,
            @JsonProperty("repeatPassword") String repeatPassword, @JsonProperty("policyVersionId") JsonNode policyId,
            @JsonProperty("policyAccepted") boolean policyAccepted, @JsonProperty("device") String device) {
        return new RegisterRequest(email, password, repeatPassword,
                PolicyConsentRequest.fromJson(policyId).policyVersionId(), policyAccepted, device);
    }

    @JsonAnySetter
    public void rejectUnknown(String key, JsonNode value) {
        throw new IllegalArgumentException("Trường không được hỗ trợ");
    }

    @Override
    public String toString() {
        return "RegisterRequest[redacted]";
    }
}
