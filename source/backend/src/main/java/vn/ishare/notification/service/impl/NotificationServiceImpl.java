package vn.ishare.notification.service.impl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.administration.entity.Ban;
import vn.ishare.administration.entity.Report;
import vn.ishare.administration.entity.Warning;
import vn.ishare.common.dto.sse.SseMessage;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.SseService;
import vn.ishare.group.dto.internal.SuccessionPlan;
import vn.ishare.notification.dto.ChatNotificationEvent;
import vn.ishare.notification.dto.DeliveryBatch;
import vn.ishare.notification.dto.DeliveryDecision;
import vn.ishare.notification.dto.DeliveryReceipt;
import vn.ishare.notification.dto.GoogleLinkedNotice;
import vn.ishare.notification.dto.MentionNotice;
import vn.ishare.notification.dto.NotificationDeliveryCommand;
import vn.ishare.notification.dto.OwnerTransferredNotice;
import vn.ishare.notification.dto.PasswordChangedNotice;
import vn.ishare.notification.dto.PollEndedNotice;
import vn.ishare.notification.dto.UpvoteOutcome;
import vn.ishare.notification.dto.response.ReadAllReceipt;
import vn.ishare.notification.dto.response.ReadReceipt;
import vn.ishare.notification.entity.Notification;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.repository.NotificationRepository;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.notification.service.interfaces.UpvoteNotificationService;
import vn.ishare.notification.spi.NotificationUserPort;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.user.dto.internal.GoogleLinkedContext;
import vn.ishare.user.dto.internal.PasswordChangedContext;
import vn.ishare.user.entity.User;

@Service
public class NotificationServiceImpl implements NotificationService {

	@PersistenceContext
	private EntityManager em;

	private final NotificationRepository notifications;
	private final SseService sse;
	private final NotificationUserPort userPort;
	private final NotificationPolicy policy;
	private final NotificationPushDispatcher pushDispatcher;
	private final UpvoteNotificationService upvoteService;

	public NotificationServiceImpl(
		NotificationRepository notifications,
		SseService sse,
		NotificationUserPort userPort,
		NotificationPolicy policy,
		NotificationPushDispatcher pushDispatcher,
		UpvoteNotificationService upvoteService) {
		this.notifications = notifications;
		this.sse = sse;
		this.userPort = userPort;
		this.policy = policy;
		this.pushDispatcher = pushDispatcher;
		this.upvoteService = upvoteService;
	}

	@Override
	@Transactional
	public DeliveryReceipt create(NotificationDeliveryCommand command) {
		DeliveryReceipt receipt = persistCommand(command);
		pushDispatcher.dispatchAfterCommit(receipt);
		return receipt;
	}

	@Override
	@Transactional
	public DeliveryBatch createBatch(List<NotificationDeliveryCommand> commands) {
		if (commands == null || commands.isEmpty()) {
			return new DeliveryBatch(List.of());
		}
		List<DeliveryReceipt> receipts = new ArrayList<>(commands.size());
		for (NotificationDeliveryCommand command : commands) {
			receipts.add(persistCommand(command));
		}
		pushDispatcher.dispatchBatchAfterCommit(receipts);
		return new DeliveryBatch(List.copyOf(receipts));
	}

	@Override
	@Transactional
	public DeliveryReceipt onFirstFollow(User follower, User followed, Instant occurredAt) {
		Long followerId = follower.getId();
		Long followedId = followed.getId();
		if (followerId != null && followedId != null && notifications.existsFirstFollow(followerId, followedId)) {
			return new DeliveryReceipt(followedId, null, DeliveryDecision.SUPPRESS_CONTEXT, 0L);
		}
		return create(NotificationDeliveryCommand.social(
			NotificationEventType.NEW_FOLLOWER, followed, follower, null, null, occurredAt));
	}

	@Override
	@Transactional
	public DeliveryReceipt onFirstPublicPost(User author, User follower, Post post, Instant occurredAt) {
		return create(NotificationDeliveryCommand.social(
			NotificationEventType.FOLLOWED_USER_NEW_POST, follower, author, post, null, occurredAt));
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void moderationNotice(
		NotificationEventType type,
		long recipientId,
		@Nullable Long warningId,
		@Nullable Long banId,
		@Nullable Long reportId,
		@Nullable String appealLink,
		Instant occurredAt) {
		notifications.saveAndFlush(Notification.create(
			type,
			false,
			occurredAt,
			occurredAt,
			appealLink,
			em.getReference(User.class, recipientId),
			null,
			null,
			null,
			null,
			reportId == null ? null : em.getReference(Report.class, reportId),
			warningId == null ? null : em.getReference(Warning.class, warningId),
			banId == null ? null : em.getReference(Ban.class, banId),
			null,
			null,
			null,
			null));
	}

	@Override
	public void pushCreated(long recipientId) {
		long unread = notifications.countUnread(recipientId);
		sse.send(recipientId, new SseMessage<>("notification.created", Map.of("recipientId", recipientId)));
		sse.send(recipientId, new SseMessage<>("notification.unread-count", Map.of("unreadCount", unread)));
	}

	@Override
	public void pushChatNotification(long recipientId, ChatNotificationEvent event) {
		sse.send(recipientId, new SseMessage<>("notification.chat", event));
	}

	private DeliveryReceipt persistCommand(NotificationDeliveryCommand command) {
		Long recipientId = command.recipient().getId();
		if (recipientId == null) {
			return new DeliveryReceipt(0L, null, DeliveryDecision.SUPPRESS_ACCOUNT_STATE, 0L);
		}
		Long postId = command.post() != null ? command.post().getId() : null;
		Long commentId = command.comment() != null ? command.comment().getId() : null;
		DeliveryDecision decision = policy.evaluate(
			command.eventType(), command.recipient(), command.actor(), postId, commentId);
		if (decision != DeliveryDecision.ALLOW) {
			return new DeliveryReceipt(recipientId, null, decision, 0L);
		}
		Notification saved = notifications.saveAndFlush(Notification.create(
			command.eventType(),
			false,
			command.occurredAt(),
			command.occurredAt(),
			command.appealLink(),
			command.recipient(),
			command.actor(),
			command.post(),
			command.comment(),
			command.group(),
			command.report(),
			command.warning(),
			command.ban(),
			command.appeal(),
			command.proposal(),
			command.badge(),
			command.earnedTitle()));
		long unread = notifications.countUnread(recipientId);
		return new DeliveryReceipt(recipientId, saved.getId(), DeliveryDecision.ALLOW, unread);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public GoogleLinkedNotice googleLinked(GoogleLinkedContext context) {
		Notification row = notifications.saveAndFlush(Notification.create(
			NotificationEventType.GOOGLE_LINKED, false, context.occurredAt(), context.occurredAt(),
			null, context.recipient(), null, null, null, null, null, null, null, null, null, null, null));
		return new GoogleLinkedNotice(context.recipient().getId(), row.getId(), context.occurredAt());
	}

	@Override
	public void pushGoogleLinked(GoogleLinkedNotice notice) {
		long unread = notifications.countUnread(notice.recipientId());
		pushDispatcher.sendNow(notice.recipientId(), notice.notificationId(), unread);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public PasswordChangedNotice passwordChanged(PasswordChangedContext context) {
		Notification row = notifications.saveAndFlush(Notification.create(
			NotificationEventType.PASSWORD_CHANGED, false, context.occurredAt(), context.occurredAt(),
			null, context.recipient(), null, null, null, null, null, null, null, null, null, null, null));
		return new PasswordChangedNotice(context.recipient().getId(), row.getId(), context.occurredAt());
	}

	@Override
	public void pushPasswordChanged(PasswordChangedNotice notice) {
		long unread = notifications.countUnread(notice.recipientId());
		pushDispatcher.sendNow(notice.recipientId(), notice.notificationId(), unread);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public List<OwnerTransferredNotice> ownerTransferred(SuccessionPlan plan, Instant now) {
		List<OwnerTransferredNotice> receipts = new ArrayList<>();
		for (var transfer : plan.transfers()) {
			Notification row = notifications.saveAndFlush(Notification.create(
				NotificationEventType.GROUP_OWNER_TRANSFERRED, false, now, now,
				null, transfer.recipient(), null, null, null, transfer.group(),
				null, null, null, null, null, null, null));
			receipts.add(new OwnerTransferredNotice(transfer.recipient().getId(), row.getId()));
		}
		return List.copyOf(receipts);
	}

	@Override
	public void pushOwnerTransferred(OwnerTransferredNotice notice) {
		long unread = notifications.countUnread(notice.recipientId());
		pushDispatcher.sendNow(notice.recipientId(), notice.notificationId(), unread);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public List<PollEndedNotice> pollEnded(Post post, List<User> recipients, Instant occurredAt) {
		if (recipients == null || recipients.isEmpty()) {
			return List.of();
		}
		var seen = new LinkedHashSet<Long>();
		var notices = new ArrayList<PollEndedNotice>();
		long postId = post.getId() != null ? post.getId() : 0L;
		for (var recipient : recipients) {
			if (recipient == null || recipient.getId() == null || !seen.add(recipient.getId())) {
				continue;
			}
			if (policy.evaluate(NotificationEventType.POLL_ENDED, recipient, null, post.getId(), null)
				!= DeliveryDecision.ALLOW) {
				continue;
			}
			Notification row = notifications.saveAndFlush(Notification.create(
				NotificationEventType.POLL_ENDED, false, occurredAt, occurredAt,
				null, recipient, null, post, null, null, null, null, null, null, null, null, null));
			notices.add(new PollEndedNotice(recipient.getId(), row.getId(), postId));
		}
		return List.copyOf(notices);
	}

	@Override
	public void pushPollEnded(List<PollEndedNotice> notices) {
		if (notices == null || notices.isEmpty()) {
			return;
		}
		for (PollEndedNotice notice : notices) {
			long unread = notifications.countUnread(notice.recipientId());
			pushDispatcher.sendNow(notice.recipientId(), notice.notificationId(), unread);
		}
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public MentionNotice recordMention(
		User recipient,
		User actor,
		@Nullable Post post,
		@Nullable Comment comment,
		Instant occurredAt) {
		Long recipientId = recipient.getId() != null ? recipient.getId() : 0L;
		Long postId = post != null ? post.getId() : null;
		Long commentId = comment != null ? comment.getId() : null;
		if (policy.evaluate(NotificationEventType.MENTION, recipient, actor, postId, commentId)
			!= DeliveryDecision.ALLOW) {
			return new MentionNotice(recipientId, 0L);
		}
		Notification row = notifications.saveAndFlush(Notification.create(
			NotificationEventType.MENTION, false, occurredAt, occurredAt,
			null, recipient, actor, post, comment, null, null, null, null, null, null, null, null));
		return new MentionNotice(recipientId, row.getId());
	}

	@Override
	public void pushMentions(List<MentionNotice> notices) {
		if (notices == null || notices.isEmpty()) {
			return;
		}
		for (MentionNotice notice : notices) {
			if (notice.notificationId() > 0L) {
				long unread = notifications.countUnread(notice.recipientId());
				pushDispatcher.sendNow(notice.recipientId(), notice.notificationId(), unread);
			}
		}
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void postOutcome(
		NotificationEventType type,
		User recipient,
		Post post,
		Instant occurredAt) {
		if (policy.evaluate(type, recipient, null, post.getId(), null) != DeliveryDecision.ALLOW) {
			return;
		}
		notifications.saveAndFlush(Notification.create(
			type, false, occurredAt, occurredAt,
			null, recipient, null, post, null, null, null, null, null, null, null, null, null));
	}

	@Override
	public void pushPostOutcome(long recipientId) {
		long unread = notifications.countUnread(recipientId);
		sse.send(recipientId, new SseMessage<>("notification.created", Map.of("recipientId", recipientId)));
		sse.send(recipientId, new SseMessage<>("notification.unread-count", Map.of("unreadCount", unread)));
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public Optional<Long> recordUpvoteDelta(
		boolean isPost,
		@Nullable Post post,
		@Nullable Comment comment,
		User recipient,
		User giver,
		boolean added,
		Instant occurredAt) {
		UpvoteOutcome outcome = upvoteService.recordUpvoteDelta(
			isPost, post, comment, recipient, giver, added, occurredAt);
		return outcome.delivered() ? Optional.of(outcome.recipientId()) : Optional.empty();
	}

	@Override
	public void pushUpvoteNotification(long recipientId) {
		long unread = notifications.countUnread(recipientId);
		sse.send(recipientId, new SseMessage<>("notification.created", Map.of("recipientId", recipientId)));
		sse.send(recipientId, new SseMessage<>("notification.unread-count", Map.of("unreadCount", unread)));
	}

	@Override
	@Transactional
	public ReadReceipt markRead(@Nullable CurrentUser actor, long notificationId) {
		NotificationUserPort.ActorContext reader = userPort.requireNotificationReader(actor);
		Notification notice = notifications.findOwnedForUpdate(reader.userId(), notificationId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Thông báo không tồn tại"));
		if (notice.markRead()) {
			notifications.flush();
		}
		long unread = notifications.countUnread(reader.userId());
		return new ReadReceipt(notificationId, true, unread);
	}

	@Override
	@Transactional
	public ReadAllReceipt markAllRead(@Nullable CurrentUser actor) {
		NotificationUserPort.ActorContext reader = userPort.requireNotificationReader(actor);
		long changed = notifications.markAllOwnedUnread(reader.userId());
		long unread = notifications.countUnread(reader.userId());
		return new ReadAllReceipt(changed, unread);
	}
}
