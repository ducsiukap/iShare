package vn.ishare.group.mapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.ishare.group.dto.response.GroupInviteLinkView;
import vn.ishare.group.dto.response.InvitePreview;
import vn.ishare.group.dto.response.InviteReceipt;
import vn.ishare.group.entity.Group;

@Component
public class InviteMapper {

	private final String frontendOrigin;

	public InviteMapper(@Value("${app.frontend.origin:http://localhost:5173}") String frontendOrigin) {
		this.frontendOrigin = frontendOrigin.endsWith("/")
			? frontendOrigin.substring(0, frontendOrigin.length() - 1)
			: frontendOrigin;
	}

	public GroupInviteLinkView link(Group group) {
		long groupId = group.getId() != null ? group.getId() : 0L;
		return new GroupInviteLinkView(groupId, frontendOrigin + "/g/" + groupId + "?invite=" + group.getInviteLink());
	}

	public InvitePreview preview(Group group) {
		return new InvitePreview(group.getName(), group.getDescription());
	}

	public InviteReceipt receipt(long groupId, long recipientId) {
		return new InviteReceipt(groupId, recipientId, true);
	}
}
