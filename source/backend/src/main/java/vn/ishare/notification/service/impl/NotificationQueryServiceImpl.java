package vn.ishare.notification.service.impl;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.dto.response.ChatUnreadView;
import vn.ishare.notification.dto.response.NotificationPageView;
import vn.ishare.notification.dto.response.UnreadCountView;
import vn.ishare.notification.entity.Notification;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.mapper.NoticeMapper;
import vn.ishare.notification.repository.CountedUpvoterRepository;
import vn.ishare.notification.repository.NotificationRepository;
import vn.ishare.notification.service.interfaces.NotificationQueryService;
import vn.ishare.notification.spi.NotificationChatPort;
import vn.ishare.notification.spi.NotificationOwnerContextPort;
import vn.ishare.notification.spi.NotificationProposalPort;
import vn.ishare.notification.spi.NotificationUserPort;

@Service
public class NotificationQueryServiceImpl implements NotificationQueryService {

	private static final int BELL_LIMIT = 10;
	private static final int PAGE_LIMIT = 20;

	private final NotificationRepository notifications;
	private final CountedUpvoterRepository countedUpvoters;
	private final NotificationUserPort userPort;
	private final NotificationChatPort chatPort;
	private final NotificationOwnerContextPort ownerContextPort;
	private final NotificationProposalPort proposalPort;
	private final NoticeCursorCodec cursorCodec;
	private final NoticeMapper mapper;

	public NotificationQueryServiceImpl(
		NotificationRepository notifications,
		CountedUpvoterRepository countedUpvoters,
		NotificationUserPort userPort,
		NotificationChatPort chatPort,
		NotificationOwnerContextPort ownerContextPort,
		NotificationProposalPort proposalPort,
		NoticeCursorCodec cursorCodec,
		NoticeMapper mapper) {
		this.notifications = Objects.requireNonNull(notifications);
		this.countedUpvoters = Objects.requireNonNull(countedUpvoters);
		this.userPort = Objects.requireNonNull(userPort);
		this.chatPort = Objects.requireNonNull(chatPort);
		this.ownerContextPort = Objects.requireNonNull(ownerContextPort);
		this.proposalPort = Objects.requireNonNull(proposalPort);
		this.cursorCodec = Objects.requireNonNull(cursorCodec);
		this.mapper = Objects.requireNonNull(mapper);
	}

	@Override
	@Transactional(readOnly = true)
	public NotificationPageView list(@Nullable CurrentUser actor, String surface, @Nullable String cursor) {
		String normalizedSurface = "bell".equals(surface) ? "bell" : ("page".equals(surface) ? "page" : null);
		if (normalizedSurface == null) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Surface thông báo không hợp lệ");
		}
		NotificationUserPort.ActorContext reader = userPort.requireNotificationReader(actor);
		long uid = reader.userId();

		int limit = "bell".equals(normalizedSurface) ? BELL_LIMIT : PAGE_LIMIT;
		NoticeCursorCodec.NoticeKey key = null;
		if (cursor != null && !cursor.isBlank()) {
			if ("bell".equals(normalizedSurface)) {
				throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Chuông thông báo không hỗ trợ phân trang");
			}
			key = cursorCodec.decode(cursor, uid, normalizedSurface);
		}

		List<Notification> fetched = notifications.pageOwned(
			uid,
			key != null ? key.lastUpdatedAt() : null,
			key != null ? key.id() : null,
			PageRequest.of(0, limit + 1)
		);

		boolean hasMore = fetched.size() > limit;
		List<Notification> pageRows = hasMore ? fetched.subList(0, limit) : fetched;
		String nextCursor = null;
		if (hasMore && "page".equals(normalizedSurface) && !pageRows.isEmpty()) {
			Notification last = pageRows.getLast();
			if (last.getId() != null) {
				nextCursor = cursorCodec.encode(last.getLastUpdatedAt(), last.getId(), uid, normalizedSurface);
			}
		}

		long unreadCount = notifications.countUnread(uid);

		Set<Long> actorIds = new HashSet<>();
		Set<Long> proposalIds = new HashSet<>();
		Set<NotificationOwnerContextPort.ContextRef> refs = new HashSet<>();
		Map<Long, Long> upvoterCounts = new HashMap<>();

		for (Notification row : pageRows) {
			if (row.getActor() != null && row.getActor().getId() != null) {
				actorIds.add(row.getActor().getId());
			}
			if (row.getProposal() != null && row.getProposal().getId() != null) {
				proposalIds.add(row.getProposal().getId());
			}
			if (row.getGroup() != null && row.getGroup().getId() != null) {
				refs.add(new NotificationOwnerContextPort.ContextRef(
					NotificationOwnerContextPort.ContextKind.GROUP, row.getGroup().getId()));
			}
			if (row.getId() != null && (row.getEventType() == NotificationEventType.POST_UPVOTED
				|| row.getEventType() == NotificationEventType.COMMENT_UPVOTED)) {
				upvoterCounts.put(row.getId(), countedUpvoters.countByNotificationId(row.getId()));
			}
		}

		Map<Long, NotificationUserPort.PublicActor> actors = actorIds.isEmpty()
			? Map.of()
			: userPort.publicActors(actorIds, actor);
		Map<Long, NotificationProposalPort.ProposalStateView> proposals = proposalIds.isEmpty()
			? Map.of()
			: proposalPort.notificationState(uid, proposalIds);
		Map<NotificationOwnerContextPort.ContextRef, NotificationOwnerContextPort.NoticeContext> contexts = refs.isEmpty()
			? Map.of()
			: ownerContextPort.noticeLabelsAndActions(uid, refs);

		return mapper.page(pageRows, actors, upvoterCounts, contexts, proposals, nextCursor, unreadCount);
	}

	@Override
	@Transactional(readOnly = true)
	public UnreadCountView unread(@Nullable CurrentUser actor) {
		NotificationUserPort.ActorContext reader = userPort.requireNotificationReader(actor);
		return new UnreadCountView(notifications.countUnread(reader.userId()));
	}

	@Override
	@Transactional(readOnly = true)
	public ChatUnreadView chatUnread(@Nullable CurrentUser actor) {
		NotificationUserPort.ActorContext reader = userPort.requireAuthenticated(actor);
		return new ChatUnreadView(chatPort.unreadConversationCount(reader.userId()));
	}
}
