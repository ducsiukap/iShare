package vn.ishare.post.service.interfaces;

import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.PostLifecycleView;

public interface PostLifecycleService {

	PostLifecycleView softDelete(CurrentUser actor, long postId);

	PostLifecycleView restore(CurrentUser actor, long postId);

	boolean expireDeletedPost(long postId);
}
