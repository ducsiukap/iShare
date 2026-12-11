package vn.ishare.user.dto.internal;

/** No proof or credential value crosses the initial owner lookup. */
public record SessionLocator(long userId, long sid) {
}
