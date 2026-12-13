package vn.ishare.notification.dto;

import vn.ishare.notification.enums.EmailEventType;
import vn.ishare.notification.enums.EmailStatus;

public record EmailQueueReceipt(
	long emailId,
	EmailEventType eventType,
	EmailStatus status
) {}
