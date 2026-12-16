package vn.ishare.notification.service.impl;

import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.dto.response.NotificationTarget;
import vn.ishare.notification.entity.Notification;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.repository.NotificationRepository;
import vn.ishare.notification.service.interfaces.NotificationTargetService;
import vn.ishare.notification.spi.NotificationOwnerContextPort;
import vn.ishare.notification.spi.NotificationPostPort;
import vn.ishare.notification.spi.NotificationUserPort;

@Service
public class NotificationTargetServiceImpl implements NotificationTargetService {

	private final NotificationRepository notifications;
	private final NotificationUserPort userPort;
	private final NotificationPostPort postPort;
	private final NotificationOwnerContextPort ownerContextPort;

	public NotificationTargetServiceImpl(
		NotificationRepository notifications,
		NotificationUserPort userPort,
		NotificationPostPort postPort,
		NotificationOwnerContextPort ownerContextPort) {
		this.notifications = Objects.requireNonNull(notifications);
		this.userPort = Objects.requireNonNull(userPort);
		this.postPort = Objects.requireNonNull(postPort);
		this.ownerContextPort = Objects.requireNonNull(ownerContextPort);
	}

	@Override
	@Transactional(readOnly = true)
	public NotificationTarget resolve(@Nullable CurrentUser actor, long notificationId) {
		NotificationUserPort.ActorContext reader = userPort.requireNotificationReader(actor);
		Notification notice = notifications.findOwned(reader.userId(), notificationId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Nội dung không tồn tại"));

		if (notice.getEventType() == NotificationEventType.COMMENT_HIDDEN && notice.getComment() != null
			&& notice.getPost() != null) {
			long commentId = notice.getComment().getId();
			return postPort.resolvePostOrCommentTarget(actor, notice.getPost().getId(), commentId, "OWN_HIDDEN_COMMENT", commentId)
				.map(target -> new NotificationTarget(target.mode(), target.url()))
				.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Nội dung không tồn tại"));
		}

		if (notice.getPost() != null && notice.getPost().getId() != null) {
			Long commentId = notice.getComment() != null ? notice.getComment().getId() : null;
			String reviewContextType = null;
			Long reviewContextId = null;
			if (notice.getWarning() != null && notice.getWarning().getId() != null) {
				reviewContextType = "WARNING";
				reviewContextId = notice.getWarning().getId();
			} else if (notice.getAppeal() != null && notice.getAppeal().getId() != null) {
				reviewContextType = "APPEAL";
				reviewContextId = notice.getAppeal().getId();
			}
			return postPort.resolvePostOrCommentTarget(
					actor,
					notice.getPost().getId(),
					commentId,
					reviewContextType,
					reviewContextId
				)
				.map(t -> new NotificationTarget(t.mode(), t.url()))
				.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Nội dung không tồn tại"));
		}

		if (notice.getGroup() != null && notice.getGroup().getId() != null) {
			return resolveNonPost(actor, NotificationOwnerContextPort.ContextKind.GROUP, notice.getGroup().getId());
		}
		if (notice.getAppeal() != null && notice.getAppeal().getId() != null) {
			return resolveNonPost(actor, NotificationOwnerContextPort.ContextKind.APPEAL, notice.getAppeal().getId());
		}
		if (notice.getReport() != null && notice.getReport().getId() != null) {
			return resolveNonPost(actor, NotificationOwnerContextPort.ContextKind.REPORT, notice.getReport().getId());
		}
		if (notice.getWarning() != null && notice.getWarning().getId() != null) {
			return new NotificationTarget(NotificationPostPort.TargetMode.NORMAL, "/settings");
		}
		if (notice.getProposal() != null && notice.getProposal().getId() != null) {
			return new NotificationTarget(NotificationPostPort.TargetMode.NORMAL, "/notifications");
		}
		if (notice.getEventType() == NotificationEventType.NEW_FOLLOWER
			|| notice.getEventType() == NotificationEventType.BADGE_EARNED
			|| notice.getEventType() == NotificationEventType.WEEKLY_STAR_EARNED) {
			return new NotificationTarget(NotificationPostPort.TargetMode.NORMAL, "/notifications");
		}
		if (notice.getEventType() == NotificationEventType.PASSWORD_CHANGED
			|| notice.getEventType() == NotificationEventType.GOOGLE_LINKED) {
			return new NotificationTarget(NotificationPostPort.TargetMode.NORMAL, "/settings");
		}
		throw new BusinessException(CommonErrorCode.NOT_FOUND, "Nội dung không tồn tại");
	}

	private NotificationTarget resolveNonPost(
		@Nullable CurrentUser actor,
		NotificationOwnerContextPort.ContextKind kind,
		long id) {
		return ownerContextPort.resolveNonPostTarget(actor, new NotificationOwnerContextPort.ContextRef(kind, id))
			.map(t -> new NotificationTarget(t.mode(), t.url()))
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Nội dung không tồn tại"));
	}
}
