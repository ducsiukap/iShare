package vn.ishare.group.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.GroupInviteLinkView;
import vn.ishare.group.dto.response.InvitePreview;
import vn.ishare.group.dto.response.InviteReceipt;
import vn.ishare.group.entity.Group;
import vn.ishare.user.entity.User;

public interface GroupInviteService {

	GroupInviteLinkView getLink(@Nullable CurrentUser actor, long groupId);

	InvitePreview preview(@Nullable CurrentUser viewer, String code);

	InviteTxResult prepareInvite(@Nullable CurrentUser actor, long groupId, long recipientId);

	record InviteTxResult(
		InviteReceipt receipt,
		Group group,
		User actorUser,
		User recipientUser
	) {}
}
