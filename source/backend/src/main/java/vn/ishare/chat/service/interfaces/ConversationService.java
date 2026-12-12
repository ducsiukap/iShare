package vn.ishare.chat.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.chat.dto.response.ConversationDetailView;
import vn.ishare.chat.dto.response.ConversationView;
import vn.ishare.common.dto.response.CursorPage;
import vn.ishare.common.security.CurrentUser;

public interface ConversationService {

	/** FR-M16-03: the viewer's conversations, newest message first, 20 per page. */
	CursorPage<ConversationView> inbox(long userId, @Nullable String cursor);

	/** FR-M16-04: header of one conversation; 404 when the viewer never belonged to it. */
	ConversationDetailView getDetail(long viewerId, long conversationId);

	/** FR-M16-01: the id of the 1-1 conversation with {@code otherUserId}, created when it does not exist. */
	long openDirect(CurrentUser actor, long otherUserId);
}
