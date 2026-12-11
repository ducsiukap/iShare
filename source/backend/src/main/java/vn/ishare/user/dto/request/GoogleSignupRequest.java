package vn.ishare.user.dto.request;

import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.*;
import tools.jackson.databind.JsonNode;

public record GoogleSignupRequest(@NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{43}") String continuationHandle,
          @NotNull @Positive Long policyVersionId, @AssertTrue boolean policyAccepted,
          @NotBlank @Size(max = 1000) String device) {
     @JsonCreator
     public static GoogleSignupRequest fromJson(@JsonProperty("continuationHandle") String handle,
               @JsonProperty("policyVersionId") JsonNode policy, @JsonProperty("policyAccepted") boolean accepted,
               @JsonProperty("device") String device) {
          return new GoogleSignupRequest(handle, PolicyConsentRequest.fromJson(policy).policyVersionId(), accepted,
                    device);
     }

     @JsonAnySetter
     public void rejectUnknown(String key, JsonNode value) {
          throw new IllegalArgumentException("Trường không được hỗ trợ");
     }

     @Override
     public String toString() {
          return "GoogleSignupRequest[redacted]";
     }
}
