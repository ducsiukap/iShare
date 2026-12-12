package vn.ishare.chat.service.interfaces;

import vn.ishare.common.security.CurrentUser;

/** Entry check shared by the chat controllers (FR-M16-15). */
public interface ChatAccessService {

	/**
	 * Throws 403 FEATURE_DISABLED with the busy message while CHAT_ENABLED is off, unless the caller is an
	 * ADMIN. Banned accounts, sessions and maintenance mode are decided earlier by the request gate.
	 */
	void requireChatEnabled(CurrentUser actor);
}
