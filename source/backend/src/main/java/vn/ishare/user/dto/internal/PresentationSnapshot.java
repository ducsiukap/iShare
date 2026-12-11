package vn.ishare.user.dto.internal;
import vn.ishare.user.enums.AccountStatus;
/** Scalar owner projection; no credential, warning or entity associations. */
public record PresentationSnapshot(long userId,AccountStatus status,String displayName,String username,String avatarUrl) {}
