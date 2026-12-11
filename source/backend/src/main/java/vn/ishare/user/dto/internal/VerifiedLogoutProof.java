package vn.ishare.user.dto.internal;

import java.time.Instant;

/**
 * Verified identity only; raw credentials never cross the transaction boundary.
 */
public sealed interface VerifiedLogoutProof permits VerifiedLogoutProof.Jwt, VerifiedLogoutProof.Refresh {
     long userId();

     long sid();

     Instant expiresAt();

     record Jwt(long userId, long sid, Instant expiresAt) implements VerifiedLogoutProof {
     }

     record Refresh(long userId, long sid, String hash, Instant expiresAt) implements VerifiedLogoutProof {
          @Override
          public String toString() {
               return "VerifiedLogoutProof.Refresh[redacted]";
          }
     }
}
