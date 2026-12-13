package vn.ishare.notification.service.impl;

import java.util.EnumSet;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.notification.dto.DeliveryDecision;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.repository.MutedPostRepository;
import vn.ishare.notification.spi.NotificationPostPort;
import vn.ishare.notification.spi.NotificationUserPort;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;

@Component
public class NotificationPolicy {

	private static final Set<NotificationEventType> POST_SOCIAL_EVENTS = EnumSet.of(
		NotificationEventType.NEW_COMMENT,
		NotificationEventType.REPLY,
		NotificationEventType.MENTION,
		NotificationEventType.POST_UPVOTED,
		NotificationEventType.COMMENT_UPVOTED,
		NotificationEventType.FOLLOWED_USER_NEW_POST,
		NotificationEventType.POLL_ENDED
	);

	private final SecuritySelfPolicy securitySelfPolicy;
	private final MutedPostRepository mutedPosts;
	private final NotificationUserPort userPort;
	private final NotificationPostPort postPort;

	public NotificationPolicy(
		SecuritySelfPolicy securitySelfPolicy,
		MutedPostRepository mutedPosts,
		NotificationUserPort userPort,
		NotificationPostPort postPort) {
		this.securitySelfPolicy = securitySelfPolicy;
		this.mutedPosts = mutedPosts;
		this.userPort = userPort;
		this.postPort = postPort;
	}

	public DeliveryDecision evaluate(
		NotificationEventType eventType,
		User recipient,
		@Nullable User actor,
		@Nullable Long postId,
		@Nullable Long commentId) {
		Long recipientId = recipient.getId();
		if (recipientId == null) {
			return DeliveryDecision.SUPPRESS_ACCOUNT_STATE;
		}
		var ctx = userPort.deliveryContext(recipientId);
		if (ctx.isEmpty()) {
			return DeliveryDecision.SUPPRESS_ACCOUNT_STATE;
		}
		AccountStatus status = ctx.get().accountStatus();
		Long actorId = actor != null ? actor.getId() : null;
		DeliveryDecision base = securitySelfPolicy.evaluate(eventType, recipientId, actorId, status);
		if (base != DeliveryDecision.ALLOW) {
			return base;
		}
		if (!POST_SOCIAL_EVENTS.contains(eventType)) {
			return DeliveryDecision.ALLOW;
		}
		Long effectivePostId = postId;
		if (effectivePostId == null && commentId != null) {
			effectivePostId = postPort.resolveParentPostIdForComment(commentId).orElse(null);
		}
		if (effectivePostId != null) {
			if (mutedPosts.existsByUserIdAndPostId(recipientId, effectivePostId)) {
				return DeliveryDecision.SUPPRESS_MUTE;
			}
			if (!postPort.canReceivePostContext(effectivePostId, recipientId)) {
				return DeliveryDecision.SUPPRESS_CONTEXT;
			}
		}
		return DeliveryDecision.ALLOW;
	}
}
