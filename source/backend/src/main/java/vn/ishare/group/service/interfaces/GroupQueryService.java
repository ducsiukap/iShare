package vn.ishare.group.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.GroupDirectoryPage;
import vn.ishare.group.dto.response.GroupView;

public interface GroupQueryService {

	GroupDirectoryPage directory(@Nullable CurrentUser viewer, @Nullable String cursor, int limit);

	GroupView view(@Nullable CurrentUser viewer, long groupId, @Nullable String cursor);
}
