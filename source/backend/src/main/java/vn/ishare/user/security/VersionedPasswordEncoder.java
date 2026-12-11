package vn.ishare.user.security;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.*;
import vn.ishare.user.validation.PasswordRules;

/** Full-input new hashes, explicit legacy dispatch, and fail-closed corrupted-hash handling. */
public final class VersionedPasswordEncoder implements PasswordEncoder {
    private static final String CURRENT = "pbkdf2@SpringSecurity_v5_8";
    private final PasswordEncoder delegate = new DelegatingPasswordEncoder(CURRENT, Map.of(
        CURRENT, Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8(), "bcrypt", new BCryptPasswordEncoder()));

    @Override public String encode(CharSequence rawPassword) {
        String raw = rawPassword == null ? null : rawPassword.toString();
        if (!PasswordRules.isWellFormedUnicode(raw)) throw new IllegalArgumentException("Valid Unicode password required");
        return delegate.encode(raw);
    }

    @Override public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || !supported(encodedPassword)) return false;
        String raw = rawPassword.toString();
        if (!PasswordRules.isWellFormedUnicode(raw)) return false;
        // Never emulate legacy bcrypt truncation: different accepted Unicode inputs must stay distinct.
        if (encodedPassword.startsWith("{bcrypt}") && raw.getBytes(StandardCharsets.UTF_8).length > 72)
            return false;
        try { return delegate.matches(raw, encodedPassword); }
        catch (IllegalArgumentException invalidStoredHash) { return false; }
    }

    @Override public boolean upgradeEncoding(String encodedPassword) {
        if (!supported(encodedPassword)) return false;
        try { return delegate.upgradeEncoding(encodedPassword); }
        catch (IllegalArgumentException invalidStoredHash) { return false; }
    }

    private static boolean supported(String encoded) {
        return encoded != null && (encoded.startsWith("{" + CURRENT + "}") || encoded.startsWith("{bcrypt}"));
    }
}
