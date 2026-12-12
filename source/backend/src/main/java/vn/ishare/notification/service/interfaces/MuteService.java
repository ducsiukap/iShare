package vn.ishare.notification.service.interfaces;

import java.util.Set;

/** Read side of per-conversation notification muting. Muting itself is not implemented yet. */
public interface MuteService {

	boolean isChatMuted(long userId, long conversationId);

	Set<Long> mutedConversationIds(long userId);
}
