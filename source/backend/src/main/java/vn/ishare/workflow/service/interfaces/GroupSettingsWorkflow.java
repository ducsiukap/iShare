package vn.ishare.workflow.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.request.GroupSettingsRequest;
import vn.ishare.group.dto.response.GroupSettingsView;

public interface GroupSettingsWorkflow {

	GroupSettingsView updateSettings(@Nullable CurrentUser actor, long groupId, GroupSettingsRequest request);
}
