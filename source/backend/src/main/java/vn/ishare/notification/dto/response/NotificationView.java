package vn.ishare.notification.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.notification.enums.NotificationEventType;

public record NotificationView(
	long id,
	NotificationEventType eventType,
	boolean isRead,
	Instant occurredAt,
	Instant lastUpdatedAt,
	@Nullable PublicActorView actor,
	String text,
	@Nullable ProposalPresentationView proposal,
	boolean canAppeal,
	String targetKind) {}
