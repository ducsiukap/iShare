package vn.ishare.user.integration.google;

import java.time.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.*;
import vn.ishare.user.security.TokenHasher;

/**
 * A rollback may release a lease; a committed/unknown outcome permanently
 * consumes it.
 */
@Component
public class GoogleContinuationStore {
     private static final class Entry {
          final GoogleIdentity identity;
          final String challenge;
          final Instant expires;
          String reservation;

          Entry(GoogleIdentity identity, String challenge, Instant expires) {
               this.identity = identity;
               this.challenge = challenge;
               this.expires = expires;
          }
     }

     public record Lease(String key, String reservation, GoogleIdentity identity, Instant expiresAt) {
          @Override
          public String toString() {
               return "GoogleSignupLease[redacted]";
          }
     }

     private final Clock clock;
     private final TokenHasher tokens;
     private final Map<String, Entry> entries = new HashMap<>();

     public GoogleContinuationStore(Clock clock, TokenHasher tokens) {
          this.clock = clock;
          this.tokens = tokens;
     }

     public synchronized String issue(GoogleIdentity identity, String challenge) {
          entries.values().removeIf(e -> !clock.instant().isBefore(e.expires));
          if (entries.size() >= 4096)
               throw new BusinessException(CommonErrorCode.RATE_LIMITED);
          String raw = tokens.newOpaqueToken();
          entries.put(tokens.hash(raw), new Entry(identity, challenge, clock.instant().plusSeconds(300)));
          return raw;
     }

     public synchronized Lease reserve(String handle, String browserProof) {
          if (handle == null || browserProof == null || !handle.matches("[A-Za-z0-9_-]{43}")
                    || !browserProof.matches("[A-Za-z0-9_-]{43}"))
               throw denied();
          String key = tokens.hash(handle);
          var e = entries.get(key);
          if (e == null || !clock.instant().isBefore(e.expires) || e.reservation != null
                    || !MessageDigest.isEqual(e.challenge.getBytes(StandardCharsets.US_ASCII),
                              OAuthAttemptStore.challenge(browserProof).getBytes(StandardCharsets.US_ASCII)))
               throw denied();
          e.reservation = tokens.newOpaqueToken();
          return new Lease(key, e.reservation, e.identity, e.expires);
     }

     public synchronized void release(Lease lease) {
          var e = owned(lease);
          if (e != null) {
               if (clock.instant().isBefore(e.expires))
                    e.reservation = null;
               else
                    entries.remove(lease.key());
          }
     }

     public synchronized void consume(Lease lease) {
          if (owned(lease) != null)
               entries.remove(lease.key());
     }

     public synchronized void uncertain(Lease lease) {
          consume(lease);
     }

     private Entry owned(Lease lease) {
          var e = entries.get(lease.key());
          return e != null && Objects.equals(e.reservation, lease.reservation()) ? e : null;
     }

     private static BusinessException denied() {
          return new BusinessException(CommonErrorCode.UNAUTHENTICATED);
     }
}
