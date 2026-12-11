package vn.ishare.user.dto.internal;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.user.enums.*;

public record StreamSessionState(long userId, long sid, Instant expiresAt, UserRole role, AccountStatus status,
          VerificationLevel verification, @Nullable Instant banEndsAt) {
}
