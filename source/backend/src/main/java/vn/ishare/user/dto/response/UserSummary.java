package vn.ishare.user.dto.response;

import org.jspecify.annotations.Nullable;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;

/** Identity facts other modules need to decide on an account (role, status) and to name it. Names and avatar are raw, not masked. */
public record UserSummary(long userId, @Nullable String username, @Nullable String displayName, UserRole role,
	AccountStatus status, @Nullable String avatarUrl) { }
