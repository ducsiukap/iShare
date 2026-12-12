package vn.ishare.post.service.interfaces;

import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.PostLockView;
import vn.ishare.post.enums.LockLevel;

public interface PostLockService {

	PostLockView setLock(CurrentUser actor, long postId, LockLevel targetLevel);
}
