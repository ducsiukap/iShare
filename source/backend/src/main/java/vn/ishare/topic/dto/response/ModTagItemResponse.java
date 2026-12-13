package vn.ishare.topic.dto.response;

import vn.ishare.topic.enums.TagStatus;

/** HTTP response item for {@code GET /api/v1/mod/tags}. */
public record ModTagItemResponse(long id, String name, TagStatus status, long postCount) {

	public static ModTagItemResponse from(ModTagItemView view) {
		return new ModTagItemResponse(view.id(), view.name(), view.status(), view.postCount());
	}
}
