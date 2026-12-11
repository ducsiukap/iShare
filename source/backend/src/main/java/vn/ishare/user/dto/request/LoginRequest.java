package vn.ishare.user.dto.request;

import jakarta.validation.constraints.*;
import java.util.Locale;

public record LoginRequest(@NotBlank @Email String email, @NotBlank String password,
          @NotBlank @Size(max = 1000) String device) {
     public LoginRequest {
          if (email != null)
               email = email.strip().toLowerCase(Locale.ROOT);
     }

     @Override
     public String toString() {
          return "LoginRequest[redacted]";
     }
}
