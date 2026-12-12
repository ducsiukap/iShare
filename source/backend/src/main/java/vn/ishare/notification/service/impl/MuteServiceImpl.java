package vn.ishare.notification.service.impl;

import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.notification.repository.MutedConversationRepository;
import vn.ishare.notification.service.interfaces.MuteService;

@Service
@Transactional(readOnly = true)
public class MuteServiceImpl implements MuteService {
	private final MutedConversationRepository muted;

	public MuteServiceImpl(MutedConversationRepository muted) {
		this.muted = muted;
	}

	@Override
	public boolean isChatMuted(long userId, long conversationId) {
		return muted.isMuted(userId, conversationId);
	}

	@Override
	public Set<Long> mutedConversationIds(long userId) {
		return Set.copyOf(muted.findMutedConversationIds(userId));
	}
}
