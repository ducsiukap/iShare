package vn.ishare.group.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.GroupMemberPage;

public interface MembershipQueryService {

	GroupMemberPage members(@Nullable CurrentUser viewer, long groupId, @Nullable String cursor);
}
