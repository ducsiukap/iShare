package vn.ishare.user.dto.internal;

import vn.ishare.user.enums.*;

/**
 * Minimal authority projection, with no password, email, or inverse
 * collections.
 */
public record UserAccessSnapshot(long userId, UserRole role, AccountStatus status, VerificationLevel verification) {
}
