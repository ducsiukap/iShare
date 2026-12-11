package vn.ishare.user.dto.internal;

import org.jspecify.annotations.Nullable;
import vn.ishare.user.enums.AccountStatus;

public record CredentialSnapshot(long userId, @Nullable String passwordHash, AccountStatus status,
          boolean googleLinked) {
     @Override
     public String toString() {
          return "CredentialSnapshot[redacted]";
     }
}
