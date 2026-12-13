package vn.ishare.group.mapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.ishare.group.dto.response.CreatedGroupView;
import vn.ishare.group.dto.response.GroupDeletionView;
import vn.ishare.group.dto.response.GroupSettingsView;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupMember;

@Component
public class GroupMapper {

	private final String frontendOrigin;

	public GroupMapper(@Value("${app.frontend.origin:http://localhost:5173}") String frontendOrigin) {
		this.frontendOrigin = frontendOrigin.endsWith("/")
			? frontendOrigin.substring(0, frontendOrigin.length() - 1)
			: frontendOrigin;
	}

	public CreatedGroupView created(Group group, GroupMember ownerMember) {
		long id = group.getId() != null ? group.getId() : 0L;
		String inviteUrl = frontendOrigin + "/g/" + id + "?invite=" + group.getInviteLink();
		return new CreatedGroupView(
			id,
			group.getName(),
			group.getDescription(),
			group.getPrivacy(),
			ownerMember.getRole(),
			ownerMember.getJoinedAt(),
			inviteUrl);
	}

	public GroupSettingsView settings(Group group, int acceptedCount) {
		long id = group.getId() != null ? group.getId() : 0L;
		return new GroupSettingsView(
			id,
			group.getName(),
			group.getDescription(),
			group.getPrivacy(),
			group.isPreApprovalOn(),
			group.isAnonymousOn(),
			group.getJoinQuestion(),
			acceptedCount);
	}

	public GroupDeletionView deleted(Group group) {
		long id = group.getId() != null ? group.getId() : 0L;
		return new GroupDeletionView(id, group.isDeleted());
	}
}
