package vn.ishare.topic.dto.response;

import vn.ishare.topic.enums.TagStatus;

/** Service-layer view of a tag row on the moderation catalog (SCR-M05-04). */
public record ModTagItemView(long id, String name, TagStatus status, long postCount) {
}
