package vn.ishare.topic.dto.response;

import vn.ishare.topic.enums.TagStatus;

/** HTTP response payload for {@code POST /api/v1/mod/tags/{tagId}/disable|enable}. */
public record TagResponse(long id, String name, TagStatus status) {

	public static TagResponse from(TagView view) {
		return new TagResponse(view.id(), view.name(), view.status());
	}
}
