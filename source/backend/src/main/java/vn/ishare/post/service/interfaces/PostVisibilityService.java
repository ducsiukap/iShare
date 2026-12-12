package vn.ishare.post.service.interfaces;

import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.PostVisibilityView;

public interface PostVisibilityService {

	PostVisibilityView setHidden(CurrentUser actor, long postId, boolean hidden);
}
