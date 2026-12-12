package vn.ishare.chat.service.interfaces;

/** Chat facts other modules need. Not behind the CHAT_ENABLED switch (FR-M16-15.07). */
public interface ChatQueryService {

	/** Conversations holding at least one message the user has not read (FR-M16-07.10). */
	long unreadConversationCount(long userId);
}
