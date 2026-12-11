package vn.ishare.common.security;

/** Trusted identity produced only after token verification; claims never supply current authority. */
public record CurrentUser(long userId, long sid) {
    public CurrentUser {
        if (userId <= 0 || sid <= 0) throw new IllegalArgumentException("Positive identity and session required");
    }
}
