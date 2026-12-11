package vn.ishare.user.dto.response;

import java.util.Map;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

public sealed interface OAuthOutcome {
     String requestId();

     record Authenticated(String requestId, AuthView auth) implements OAuthOutcome {
          @JsonProperty("kind")
          public String kind() {
               return "AUTHENTICATED";
          }

          @Override
          public String toString() {
               return "OAuthOutcome.Authenticated[redacted]";
          }
     }

     record SignupRequired(String requestId, String continuationHandle) implements OAuthOutcome {
          @JsonProperty("kind")
          public String kind() {
               return "SIGNUP_REQUIRED";
          }

          @Override
          public String toString() {
               return "OAuthOutcome.SignupRequired[redacted]";
          }
     }

     record Failure(String requestId, int httpStatus, @Nullable Map<String, Object> data) implements OAuthOutcome {
          @JsonProperty("kind")
          public String kind() {
               return "FAILED";
          }
     }
}
