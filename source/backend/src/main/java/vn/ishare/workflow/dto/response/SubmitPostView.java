package vn.ishare.workflow.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.enums.PublishState;

public record SubmitPostView(
	long id,
	PublishState publishState,
	String outcome,
	boolean isInReviewQueue,
	boolean isAwaitingGroupReview,
	@Nullable Instant publishedAt
) {}
