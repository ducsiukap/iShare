package vn.ishare.notification.mapper;

import org.springframework.stereotype.Component;
import vn.ishare.notification.dto.response.MuteStateView;

/** Maps persisted mute state to API response DTOs. */
@Component
public class PreferenceMapper {

	public MuteStateView forPost(long postId, boolean muted) {
		return new MuteStateView(postId, muted, null);
	}

	public MuteStateView forConversation(long conversationId, boolean muted) {
		return new MuteStateView(conversationId, muted, null);
	}

	public MuteStateView forGlobalChat(boolean allChatMuted) {
		return new MuteStateView(null, allChatMuted, allChatMuted);
	}
}
