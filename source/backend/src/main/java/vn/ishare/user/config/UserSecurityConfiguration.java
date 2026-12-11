package vn.ishare.user.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.ishare.user.security.VersionedPasswordEncoder;

/**
 * Full-input encoding for new passwords; explicit prefix compatibility for
 * existing fixtures.
 */
@Configuration(proxyBeanMethods = false)
public class UserSecurityConfiguration {
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new VersionedPasswordEncoder();
    }
}
