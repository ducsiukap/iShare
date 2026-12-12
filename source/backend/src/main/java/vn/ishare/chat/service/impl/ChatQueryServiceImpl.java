package vn.ishare.chat.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.chat.repository.ConversationMemberRepository;
import vn.ishare.chat.service.interfaces.ChatQueryService;

@Service
@Transactional(readOnly = true)
public class ChatQueryServiceImpl implements ChatQueryService {
	private final ConversationMemberRepository members;

	public ChatQueryServiceImpl(ConversationMemberRepository members) {
		this.members = members;
	}

	@Override
	public long unreadConversationCount(long userId) {
		return members.countUnreadConversations(userId);
	}
}
