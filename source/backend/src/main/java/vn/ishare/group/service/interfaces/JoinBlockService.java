package vn.ishare.group.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.JoinBlockPage;
import vn.ishare.group.dto.response.JoinBlockView;

public interface JoinBlockService {

	JoinBlockPage list(@Nullable CurrentUser actor, long groupId, @Nullable String cursor);

	JoinBlockView setBlocked(@Nullable CurrentUser actor, long groupId, long targetUserId, boolean blocked);
}
