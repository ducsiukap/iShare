package vn.ishare.user.dto.response;

/** Bootstrap/merge response deliberately excludes both token values. */
public record SessionSnapshot(SessionUser user, AccessView access) {
}
