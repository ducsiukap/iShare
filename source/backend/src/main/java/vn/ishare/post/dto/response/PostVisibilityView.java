package vn.ishare.post.dto.response;

import vn.ishare.post.enums.PublishState;

public record PostVisibilityView(
	long id,
	PublishState publishState,
	boolean isEditedWhileHidden,
	boolean rescanEnqueued
) {}
