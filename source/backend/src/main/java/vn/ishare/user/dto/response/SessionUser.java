package vn.ishare.user.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;
import vn.ishare.user.enums.UserRole;

/**
 * Explicit session identity allowlist; never contains credentials or entity
 * associations.
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record SessionUser(long id, @Nullable String username, @Nullable String displayName,
                @Nullable String avatarUrl, UserRole role) {
}
