package vn.ishare.user.service.interfaces;

import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Trusted owner API; Administration must synchronize this in its required-write
 * transaction.
 */
public interface UserRestrictionService {
    Optional<Instant> currentBanDeadline(long userId);

    void setBanDeadline(long userId, @Nullable Instant endsAt);

    boolean isOnProbation(long userId, Instant now);
}
