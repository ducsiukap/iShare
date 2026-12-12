package vn.ishare.chat.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.chat.dto.internal.ActiveRecipientRow;
import vn.ishare.chat.dto.internal.MessageRow;
import vn.ishare.chat.dto.internal.ReadMarkResult;
import vn.ishare.chat.dto.internal.ReaderRow;
import vn.ishare.chat.dto.internal.SendMessageResult;
import vn.ishare.chat.dto.response.ChatPerson;
import vn.ishare.chat.dto.response.MessageView;
import vn.ishare.chat.dto.response.ReceiptView;
import vn.ishare.chat.entity.Conversation;
import vn.ishare.chat.entity.ConversationMember;
import vn.ishare.chat.entity.Message;
import vn.ishare.chat.repository.ConversationMemberRepository;
import vn.ishare.chat.repository.MessageRepository;
import vn.ishare.chat.service.interfaces.MessageService;
import vn.ishare.common.dto.response.CursorPage;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.util.pagination.Cursors;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;

@Service
public class MessageServiceImpl implements MessageService {
	static final int PAGE_SIZE = 20;
	/** BR-M16-09: at most this many messages per sender per conversation inside the window. */
	static final int RATE_LIMIT = 30;
	static final Duration RATE_WINDOW = Duration.ofSeconds(60);
	static final String DELETED_PARTNER_MESSAGE = "Tài khoản này đã bị xóa nên bạn không gửi tin được.";
	static final String TOO_FAST_MESSAGE = "Bạn gửi quá nhanh. Vui lòng thử lại sau ít giây.";

	private final ConversationMemberRepository memberRepository;
	private final MessageRepository messageRepository;
	private final Clock clock;

	public MessageServiceImpl(ConversationMemberRepository memberRepository, MessageRepository messageRepository,
		Clock clock) {
		this.memberRepository = memberRepository;
		this.messageRepository = messageRepository;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public CursorPage<MessageView> history(long viewerId, long conversationId, @Nullable String cursor) {
		ConversationMember member = requireMember(memberRepository.findByConversationIdAndUserId(conversationId, viewerId));
		// BR-M16-27: a former member reads only what was sent before leaving.
		Instant cutoff = member.isActive() ? null : (member.getLeftAt() != null ? member.getLeftAt() : Instant.EPOCH);
		Cursors.Position position = cursor == null ? null : Cursors.decode(cursor);

		List<MessageRow> rows = messageRepository.findHistoryPage(conversationId, cutoff, position, PAGE_SIZE + 1);
		boolean hasMore = rows.size() > PAGE_SIZE;
		List<MessageRow> page = hasMore ? rows.subList(0, PAGE_SIZE) : rows;

		List<MessageView> views = new ArrayList<>(page.size());
		for (MessageRow row : page) views.add(toView(row));
		// The receipt exists only on the newest message, so only on the first page, only for a current member.
		if (position == null && member.isActive() && !views.isEmpty()) {
			MessageRow newest = page.get(0);
			views.set(0, views.get(0).withReceipt(receiptOf(conversationId, newest.id(), newest.senderId(), viewerId)));
		}
		MessageRow last = page.isEmpty() ? null : page.get(page.size() - 1);
		String next = hasMore && last != null ? Cursors.encode(last.sentAt(), last.id()) : null;
		return new CursorPage<>(views, next);
	}

	@Override
	@Transactional
	public ReadMarkResult markRead(long viewerId, long conversationId, long lastMessageId) {
		ConversationMember member = requireMember(
			memberRepository.findByConversationIdAndUserIdForUpdate(conversationId, viewerId));
		requireActive(member);
		Message message = messageRepository.findByIdAndConversationId(lastMessageId, conversationId)
			.orElseThrow(() -> BusinessException.notFound("tin nhắn"));
		boolean advanced = member.advanceLastRead(message);
		List<Long> recipients = advanced ? activeMemberIds(conversationId) : List.of();
		Message current = member.getLastReadMessage();
		return new ReadMarkResult(advanced, current != null && current.getId() != null ? current.getId() : lastMessageId,
			recipients);
	}

	@Override
	@Transactional
	public SendMessageResult send(long senderId, long conversationId, String content) {
		ConversationMember senderMember = requireMember(
			memberRepository.findByConversationIdAndUserIdForUpdate(conversationId, senderId));
		requireActive(senderMember);
		Conversation conversation = senderMember.getConversation();
		if (conversation.isDirect()) {
			AccountStatus partnerStatus = memberRepository.findDirectPartnerStatus(conversationId, senderId)
				.orElse(null);
			// BR-M16-25: only a deleted partner blocks sending; banned or deactivated ones receive it later.
			if (partnerStatus == AccountStatus.DELETED) {
				throw new BusinessException(CommonErrorCode.ACCESS_DENIED, DELETED_PARTNER_MESSAGE);
			}
		}

		Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
		User sender = senderMember.getUser();
		Message message = Message.create(conversation, sender, content, now);
		enforceRateLimit(conversationId, senderId, now);

		Message saved = messageRepository.save(message);
		senderMember.advanceLastRead(saved);

		List<ActiveRecipientRow> recipients = memberRepository.findActiveRecipients(conversationId);
		ChatIdentity identity = ChatIdentity.of(sender.getStatus(), sender.getDisplayName(), sender.getUsername(),
			sender.getProfile() == null ? null : sender.getProfile().getAvatar());
		MessageView view = new MessageView(saved.getId(), conversationId, senderId, identity.displayName(),
			identity.avatarUrl(), identity.state(), saved.getContent(), saved.getSentAt(), false,
			ReceiptView.of(List.of()));
		List<Long> activeIds = recipients.stream().map(ActiveRecipientRow::userId).toList();
		List<Long> eligible = recipients.stream()
			.filter(r -> r.userId() != senderId && r.status() != AccountStatus.DELETED)
			.map(ActiveRecipientRow::userId).toList();
		return new SendMessageResult(view, activeIds, eligible);
	}

	private void enforceRateLimit(long conversationId, long senderId, Instant now) {
		Instant windowStart = now.minus(RATE_WINDOW);
		long recent = messageRepository.countRecentBySenderInConversation(conversationId, senderId, windowStart);
		if (recent < RATE_LIMIT) return;
		Instant oldest = messageRepository.findOldestSentAtAfter(conversationId, senderId, windowStart).orElse(now);
		long waitMillis = RATE_WINDOW.toMillis() - Duration.between(oldest, now).toMillis();
		long retryAfterSeconds = Math.max(1L, (waitMillis + 999) / 1000);
		throw new BusinessException(CommonErrorCode.RATE_LIMITED, TOO_FAST_MESSAGE)
			.with("retryAfterSeconds", retryAfterSeconds);
	}

	/**
	 * FR-M16-07.06/07.07: SEEN as soon as any member other than the sender has read the message, so the
	 * status does not depend on who looks. The avatars list leaves out the sender and the viewer.
	 */
	private ReceiptView receiptOf(long conversationId, long messageId, long senderId, long viewerId) {
		List<ReaderRow> readers = memberRepository.findReaders(conversationId, messageId, Set.of(senderId));
		List<ChatPerson> people = new ArrayList<>(readers.size());
		for (ReaderRow reader : readers) {
			if (reader.userId() == viewerId) continue;
			ChatIdentity identity = ChatIdentity.of(reader.status(), reader.displayName(), reader.username(),
				reader.avatar());
			people.add(new ChatPerson(reader.userId(), identity.displayName(), identity.avatarUrl()));
		}
		return new ReceiptView(readers.isEmpty() ? ReceiptView.SENT : ReceiptView.SEEN, people);
	}

	private List<Long> activeMemberIds(long conversationId) {
		return memberRepository.findActiveRecipients(conversationId).stream().map(ActiveRecipientRow::userId).toList();
	}

	private static MessageView toView(MessageRow row) {
		ChatIdentity identity = ChatIdentity.of(row.senderStatus(), row.senderDisplayName(), row.senderUsername(),
			row.senderAvatar());
		// FR-M16-06.07: a recalled message never exposes its text, to anyone.
		return new MessageView(row.id(), row.conversationId(), row.senderId(), identity.displayName(),
			identity.avatarUrl(), identity.state(), row.recalled() ? null : row.content(), row.sentAt(),
			row.recalled(), null);
	}

	/** An outsider, including a moderator or admin, gets 404 so the conversation's existence is not revealed. */
	private static ConversationMember requireMember(java.util.Optional<ConversationMember> member) {
		return member.orElseThrow(() -> BusinessException.notFound(null));
	}

	/** A former member (LEFT or REMOVED) may read but never write. */
	private static void requireActive(ConversationMember member) {
		if (!member.isActive()) throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
	}
}
