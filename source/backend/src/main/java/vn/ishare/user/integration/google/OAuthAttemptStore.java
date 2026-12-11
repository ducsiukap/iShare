package vn.ishare.user.integration.google;

import java.time.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.*;
import vn.ishare.user.security.TokenHasher;

/**
 * Bounded one-instance transient state. Restart invalidates pending attempts.
 */
@Component
public class OAuthAttemptStore {
     public record Attempt(String state, String requestId, String browserHash, String clientChallenge, String verifier,
               String nonce, String device, Instant expiresAt) {
          @Override
          public String toString() {
               return "OAuthAttempt[redacted]";
          }
     }

     private final Clock clock;
     private final TokenHasher tokens;
     private final Map<String, Attempt> attempts = new HashMap<>();

     public OAuthAttemptStore(Clock clock, TokenHasher tokens) {
          this.clock = clock;
          this.tokens = tokens;
     }

     public synchronized Attempt create(String requestId, String browser, String clientChallenge, String device) {
          attempts.values().removeIf(a -> !clock.instant().isBefore(a.expiresAt()));
          if (attempts.size() >= 4096)
               throw new BusinessException(CommonErrorCode.RATE_LIMITED);
          var attempt = new Attempt(tokens.newOpaqueToken(), requestId, tokens.hash(browser), clientChallenge,
                    tokens.newOpaqueToken(), tokens.newOpaqueToken(), device, clock.instant().plusSeconds(300));
          attempts.put(tokens.hash(attempt.state()), attempt);
          return attempt;
     }

     public synchronized Attempt consume(String state, String browser) {
          if (state == null || browser == null)
               throw denied();
          String key = tokens.hash(state);
          var attempt = attempts.get(key);
          if (attempt == null)
               throw denied();
          if (!clock.instant().isBefore(attempt.expiresAt())) {
               attempts.remove(key);
               throw denied();
          }
          if (!MessageDigest.isEqual(attempt.browserHash().getBytes(StandardCharsets.US_ASCII),
                    tokens.hash(browser).getBytes(StandardCharsets.US_ASCII)))
               throw denied();
          attempts.remove(key);
          return attempt;
     }

     public static String challenge(String verifier) {
          try {
               return Base64.getUrlEncoder().withoutPadding().encodeToString(
                         MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
          } catch (NoSuchAlgorithmException impossible) {
               throw new IllegalStateException("SHA256 unavailable");
          }
     }

     private static BusinessException denied() {
          return new BusinessException(CommonErrorCode.UNAUTHENTICATED);
     }
}
