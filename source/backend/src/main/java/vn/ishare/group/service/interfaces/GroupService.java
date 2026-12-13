package vn.ishare.group.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.internal.SettingsOutcome;
import vn.ishare.group.dto.internal.SettingsPlan;
import vn.ishare.group.dto.request.CreateGroupRequest;
import vn.ishare.group.dto.request.GroupSettingsRequest;
import vn.ishare.group.dto.response.CreatedGroupView;
import vn.ishare.group.dto.response.GroupDeletionView;
import vn.ishare.group.dto.response.GroupSettingsView;
import vn.ishare.group.enums.GroupModState;

public interface GroupService {

	CreatedGroupView create(@Nullable CurrentUser actor, CreateGroupRequest request);

	GroupSettingsView getSettings(@Nullable CurrentUser actor, long groupId);

	SettingsPlan planSettings(@Nullable CurrentUser actor, long groupId, GroupSettingsRequest request);

	SettingsOutcome updateSettings(@Nullable CurrentUser actor, long groupId, GroupSettingsRequest request, SettingsPlan plan);

	GroupDeletionView delete(@Nullable CurrentUser actor, long groupId);

	/** Internal M08 moderation SPI (AUT-M11-006): bypasses GROUP_ENABLED and Owner gates. */
	void applyModeration(long groupId, GroupModState targetState);
}
