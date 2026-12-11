package vn.ishare.user.config;

import org.springframework.stereotype.Component;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ApplicationArguments;
import vn.ishare.user.repository.UserRepository;

/**
 * Owner-specific non-Flyway provisioning. Duplicate legacy identities fail
 * startup; never auto-repair data.
 */
@Component
public class UserIdentityConstraints implements ApplicationRunner {
    private final UserRepository users;

    public UserIdentityConstraints(UserRepository users) {
        this.users = users;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.hasDuplicateIdentities() || users.hasNonCanonicalEmail())
            throw new IllegalStateException(
                    "User identity preflight failed; resolve duplicate/noncanonical identities before startup");
        users.ensureEmailUniqueness();
        users.ensureUsernameUniqueness();
        if (!users.identityIndexReady("uq_users_email_lower", "lower(email)")
                || !users.identityIndexReady("uq_users_username_lower", "lower((username)::text)"))
            throw new IllegalStateException("User identity uniqueness is not ready; check index definitions");
    }
}
