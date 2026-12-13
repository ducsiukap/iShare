package vn.ishare.notification.service.interfaces;

import java.util.Set;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.dto.response.MuteStateView;

/**
 * Manages personal notification mute preferences for posts, conversations, and global chat.
 */
public interface MuteService {

	MuteStateView getPostMute(@Nullable CurrentUser actor, long postId);

	MuteStateView setPostMute(@Nullable CurrentUser actor, long postId, boolean desired);

	MuteStateView setConversationMute(@Nullable CurrentUser actor, long conversationId, boolean desired);

	MuteStateView getGlobalChatMute(@Nullable CurrentUser actor);

	MuteStateView setGlobalChatMute(@Nullable CurrentUser actor, boolean desired);

	boolean isPostMuted(long userId, long postId);

	boolean isChatMuted(long userId, long conversationId);

	Set<Long> mutedConversationIds(long userId);

	void clearForDeparture(long userId, long conversationId);
}
