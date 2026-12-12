package vn.ishare.chat.service.impl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.chat.dto.internal.InboxRow;
import vn.ishare.chat.dto.internal.PartnerRow;
import vn.ishare.chat.dto.response.ConversationDetailView;
import vn.ishare.chat.dto.response.ConversationView;
import vn.ishare.chat.entity.Conversation;
import vn.ishare.chat.entity.ConversationMember;
import vn.ishare.chat.enums.ConversationMemberStatus;
import vn.ishare.chat.enums.ConversationType;
import vn.ishare.chat.repository.ConversationMemberRepository;
import vn.ishare.chat.repository.ConversationRepository;
import vn.ishare.chat.service.interfaces.ConversationService;
import vn.ishare.common.dto.response.CursorPage;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.util.pagination.Cursors;
import vn.ishare.user.dto.response.UserPresentation;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.service.interfaces.UserPresentationService;
import vn.ishare.user.service.interfaces.ViewerAccessService;

@Service
public class ConversationServiceImpl implements ConversationService {
	static final int PAGE_SIZE = 20;
	static final String SELF_MESSAGE = "Bạn không thể nhắn tin cho chính mình.";
	static final String UNAVAILABLE_MESSAGE = "Bạn không thể bắt đầu trò chuyện với tài khoản này.";

	private final ConversationRepository conversationRepository;
	private final ConversationMemberRepository memberRepository;
	private final UserPresentationService presentations;
	private final ViewerAccessService viewers;

	@PersistenceContext
	private EntityManager entityManager;

	public ConversationServiceImpl(ConversationRepository conversationRepository,
		ConversationMemberRepository memberRepository, UserPresentationService presentations,
		ViewerAccessService viewers) {
		this.conversationRepository = conversationRepository;
		this.memberRepository = memberRepository;
		this.presentations = presentations;
		this.viewers = viewers;
	}

	@Override
	@Transactional(readOnly = true)
	public CursorPage<ConversationView> inbox(long userId, @Nullable String cursor) {
		Cursors.Position position = cursor == null ? null : Cursors.decode(cursor);
		List<InboxRow> rows = memberRepository.findInboxPage(userId, position, PAGE_SIZE + 1);
		boolean hasMore = rows.size() > PAGE_SIZE;
		List<InboxRow> page = hasMore ? rows.subList(0, PAGE_SIZE) : rows;

		List<ConversationView> views = new ArrayList<>(page.size());
		for (InboxRow row : page) views.add(toView(row, userId));
		String next = null;
		if (hasMore) {
			InboxRow last = page.get(page.size() - 1);
			Instant sortTime = last.lastMessageSentAt() != null ? last.lastMessageSentAt()
				: ConversationMemberRepository.NO_MESSAGE_TIME;
			next = Cursors.encode(sortTime, last.conversationId());
		}
		return new CursorPage<>(views, next);
	}

	@Override
	@Transactional(readOnly = true)
	public ConversationDetailView getDetail(long viewerId, long conversationId) {
		ConversationMember member = memberRepository.findByConversationIdAndUserId(conversationId, viewerId)
			.orElseThrow(() -> BusinessException.notFound(null));
		Conversation conversation = conversationRepository.findById(conversationId)
			.orElseThrow(() -> BusinessException.notFound(null));
		boolean former = !member.isActive();
		Instant leftAt = former ? member.getLeftAt() : null;

		if (conversation.isDirect()) {
			PartnerRow partner = memberRepository.findDirectPartner(conversationId, viewerId)
				.orElseThrow(() -> BusinessException.notFound(null));
			ChatIdentity identity = ChatIdentity.of(partner.status(), partner.displayName(), partner.username(),
				partner.avatar());
			boolean partnerDeleted = partner.status() == AccountStatus.DELETED;
			return new ConversationDetailView(conversationId, ConversationType.DIRECT, identity.displayName(), null,
				member.getStatus(), partner.status(), former || partnerDeleted, leftAt, partner.userId(),
				partnerDeleted || partner.status() == AccountStatus.DEACTIVATED ? null : partner.username(),
				identity.avatarUrl());
		}
		long memberCount = memberRepository.countActiveMembers(conversationId);
		String name = conversation.getName() != null ? conversation.getName() : "Nhóm chat";
		return new ConversationDetailView(conversationId, ConversationType.GROUP, name, memberCount,
			member.getStatus(), null, former, leftAt, null, null, null);
	}

	@Override
	@Transactional
	public long openDirect(CurrentUser actor, long otherUserId) {
		long userId = actor.userId();
		if (userId == otherUserId) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, SELF_MESSAGE);
		}
		UserPresentation other = presentations
			.present(Set.of(otherUserId), viewers.resolveViewer(Optional.of(actor)), UserPresentationService.Surface.CHAT)
			.get(otherUserId);
		if (other == null) throw BusinessException.notFound("người dùng");

		conversationRepository.lockKey(pairLockKey(userId, otherUserId));
		Optional<Long> existing = conversationRepository.findDirectConversationId(userId, otherUserId);
		if (existing.isPresent()) return existing.get();
		// FR-M16-01.07: no new conversation with an account that is banned, deactivated or deleted.
		if (other.accountStatus() != AccountStatus.ACTIVE) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, UNAVAILABLE_MESSAGE);
		}

		Conversation conversation = conversationRepository.save(new Conversation(ConversationType.DIRECT, null, null, null));
		User me = entityManager.getReference(User.class, userId);
		User partner = entityManager.getReference(User.class, otherUserId);
		memberRepository.save(new ConversationMember(null, ConversationMemberStatus.ACTIVE, null, me, conversation, null));
		memberRepository.save(new ConversationMember(null, ConversationMemberStatus.ACTIVE, null, partner, conversation, null));
		return conversation.getId();
	}

	private ConversationView toView(InboxRow row, long viewerId) {
		String name;
		String avatar = null;
		if (row.type() == ConversationType.DIRECT && row.partnerStatus() != null) {
			ChatIdentity identity = ChatIdentity.of(row.partnerStatus(), row.partnerDisplayName(), row.partnerUsername(),
				row.partnerAvatar());
			name = identity.displayName();
			avatar = identity.avatarUrl();
		} else {
			name = row.name() != null ? row.name() : "Nhóm chat";
		}
		boolean hasMessage = row.lastMessageId() != null;
		boolean recalled = hasMessage && Boolean.TRUE.equals(row.lastMessageRecalled());
		long lastRead = row.lastReadMessageId() == null ? 0L : row.lastReadMessageId();
		// FR-M16-03.06: unread = a newer visible message than the read marker, written by someone else.
		boolean unread = hasMessage && row.lastMessageId() > lastRead
			&& (row.lastMessageSenderId() == null || row.lastMessageSenderId() != viewerId);
		// muted stays false until a mute feature exists; the design merges it in the workflow layer later.
		boolean mine = hasMessage && row.lastMessageSenderId() != null && row.lastMessageSenderId() == viewerId;
		return new ConversationView(row.conversationId(), row.type(), name, avatar,
			hasMessage && !recalled ? row.lastMessageContent() : null, recalled, mine, row.lastMessageSentAt(), unread,
			false);
	}

	/** Same key for both orders of the pair. A collision between two pairs only costs a short wait. */
	public static long pairLockKey(long a, long b) {
		long low = Math.min(a, b), high = Math.max(a, b);
		return (low * 1_000_003L) ^ (high * 31L) ^ 0x4D313601L;
	}
}
