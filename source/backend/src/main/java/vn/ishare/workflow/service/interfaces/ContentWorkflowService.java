package vn.ishare.workflow.service.interfaces;

import vn.ishare.common.security.CurrentUser;
import vn.ishare.workflow.dto.response.SubmitPostView;

public interface ContentWorkflowService {

	SubmitPostView submit(CurrentUser actor, long postId);
}
