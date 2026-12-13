package vn.ishare.administration.service.interfaces.sanction;

import vn.ishare.administration.dto.response.UserSanctionsView;
import vn.ishare.common.security.CurrentUser;

public interface UserSanctionQueryService {

	/**
	 * The warnings and bans of one account. An account the viewer may not open (their own, an Admin's, a
	 * Moderator's for a Moderator) is a 404, like the cases about it.
	 */
	UserSanctionsView get(CurrentUser actor, long userId);
}
