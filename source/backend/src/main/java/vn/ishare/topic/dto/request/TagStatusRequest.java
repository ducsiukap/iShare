package vn.ishare.topic.dto.request;

import org.jspecify.annotations.Nullable;

/** Optional reason payload for tag disable/enable commands (FR-M05-09.07, FR-M05-10.06). */
public record TagStatusRequest(@Nullable String reason) {
}
