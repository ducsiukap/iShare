package vn.ishare.group.dto.internal;

import java.util.List;
import vn.ishare.group.dto.response.GroupSettingsView;
import vn.ishare.group.entity.Group;
import vn.ishare.user.entity.User;

public record SettingsOutcome(
	GroupSettingsView view,
	Group group,
	List<User> admittedUsers
) {}
