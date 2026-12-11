package vn.ishare.user.integration.google;

import java.util.Locale;

/**
 * Trusted provider-verifier output, never bind this record directly from client
 * JSON.
 */
public record GoogleIdentity(String subject, String email, boolean authoritativeEmail) {
     public GoogleIdentity {
          if (subject == null || subject.isBlank() || subject.length() > 255 || email == null || email.isBlank())
               throw new IllegalArgumentException("Invalid provider identity");
          email = email.strip().toLowerCase(Locale.ROOT);
     }

     @Override
     public String toString() {
          return "GoogleIdentity[redacted]";
     }
}
