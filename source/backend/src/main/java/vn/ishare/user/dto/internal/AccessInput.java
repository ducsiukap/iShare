package vn.ishare.user.dto.internal;

import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import vn.ishare.user.enums.*;

/** Owner read snapshot, not JWT claims or request body fields. */
public record AccessInput(UserRole role, AccountStatus status, VerificationLevel verification,
        boolean maintenance, @Nullable Long currentPolicyId, boolean currentPolicyConsented,
        @Nullable Instant banEndsAt, Instant now) {
    public AccessInput {
        Objects.requireNonNull(role);
        Objects.requireNonNull(status);
        Objects.requireNonNull(verification);
        Objects.requireNonNull(now);
    }
}
