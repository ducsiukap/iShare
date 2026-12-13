package vn.ishare.topic.dto.response;

import vn.ishare.topic.enums.TagStatus;

/** Service-layer view returned after disabling or re-enabling a tag. */
public record TagView(long id, String name, TagStatus status) {
}
