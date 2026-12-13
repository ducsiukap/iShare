package vn.ishare.notification.dto;

import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.entity.Group;
import vn.ishare.administration.entity.Appeal;
import vn.ishare.administration.entity.Ban;
import vn.ishare.administration.entity.Proposal;
import vn.ishare.administration.entity.Report;
import vn.ishare.administration.entity.Warning;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.statistics.entity.Badge;
import vn.ishare.statistics.entity.EarnedTitle;
import vn.ishare.user.entity.User;

public record NotificationDeliveryCommand(
	NotificationEventType eventType,
	User recipient,
	@Nullable User actor,
	@Nullable Post post,
	@Nullable Comment comment,
	@Nullable Group group,
	@Nullable Report report,
	@Nullable Warning warning,
	@Nullable Ban ban,
	@Nullable Appeal appeal,
	@Nullable Proposal proposal,
	@Nullable Badge badge,
	@Nullable EarnedTitle earnedTitle,
	@Nullable String appealLink,
	Instant occurredAt
) {
	public NotificationDeliveryCommand {
		Objects.requireNonNull(eventType, "eventType must not be null");
		Objects.requireNonNull(recipient, "recipient must not be null");
		Objects.requireNonNull(occurredAt, "occurredAt must not be null");
	}

	public static NotificationDeliveryCommand social(
		NotificationEventType eventType,
		User recipient,
		@Nullable User actor,
		@Nullable Post post,
		@Nullable Comment comment,
		Instant occurredAt) {
		return new NotificationDeliveryCommand(
			eventType, recipient, actor, post, comment,
			null, null, null, null, null, null, null, null, null, occurredAt);
	}

	public static NotificationDeliveryCommand groupEvent(
		NotificationEventType eventType,
		User recipient,
		@Nullable User actor,
		Group group,
		@Nullable Proposal proposal,
		Instant occurredAt) {
		return new NotificationDeliveryCommand(
			eventType, recipient, actor, null, null,
			group, null, null, null, null, proposal, null, null, null, occurredAt);
	}
}
