package vn.ishare.notification.service.impl;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.notification.dto.DeliveryDecision;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.user.enums.AccountStatus;

@Component
public class SecuritySelfPolicy {

	private static final Set<NotificationEventType> SECURITY_SELF_TYPES = EnumSet.of(
		NotificationEventType.PASSWORD_CHANGED,
		NotificationEventType.GOOGLE_LINKED,
		NotificationEventType.WARNING_ISSUED,
		NotificationEventType.BANNED,
		NotificationEventType.UNBANNED,
		NotificationEventType.BAN_APPEAL_CONCLUDED,
		NotificationEventType.POST_APPEAL_CONCLUDED,
		NotificationEventType.WARNING_APPEAL_CONCLUDED
	);

	public boolean isSecuritySelfEvent(NotificationEventType eventType) {
		return SECURITY_SELF_TYPES.contains(eventType);
	}

	public DeliveryDecision evaluate(
		NotificationEventType eventType,
		long recipientId,
		@Nullable Long actorId,
		AccountStatus accountStatus) {
		if (accountStatus == AccountStatus.DELETED) {
			return DeliveryDecision.SUPPRESS_ACCOUNT_STATE;
		}
		if (isSecuritySelfEvent(eventType)) {
			return DeliveryDecision.ALLOW;
		}
		if (accountStatus != AccountStatus.ACTIVE) {
			return DeliveryDecision.SUPPRESS_ACCOUNT_STATE;
		}
		if (actorId != null && Objects.equals(actorId, recipientId)) {
			return DeliveryDecision.SUPPRESS_SELF;
		}
		return DeliveryDecision.ALLOW;
	}
}
