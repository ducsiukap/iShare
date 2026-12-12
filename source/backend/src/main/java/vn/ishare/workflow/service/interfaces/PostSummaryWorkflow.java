package vn.ishare.workflow.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.workflow.dto.response.SummaryView;

public interface PostSummaryWorkflow {

	SummaryView request(@Nullable CurrentUser actor, long postId);
}
