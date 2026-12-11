package vn.ishare.user.dto.response;

import java.time.Instant;

/** Immutable projection of a single published policy version. */
public record PolicyView(long id, String version, String content, Instant releasedAt) {
}
