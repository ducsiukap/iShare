package vn.ishare.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.administration.entity.Appeal;
import vn.ishare.administration.entity.Ban;
import vn.ishare.administration.entity.Proposal;
import vn.ishare.administration.entity.Report;
import vn.ishare.administration.entity.Warning;
import vn.ishare.group.entity.Group;
import vn.ishare.notification.entity.CountedUpvoter;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.statistics.entity.Badge;
import vn.ishare.statistics.entity.EarnedTitle;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(
	name = "notifications",
	indexes = {
		@Index(name = "ix_notifications_recipient_updated_id", columnList = "recipient_id, last_updated_at DESC, id DESC"),
		@Index(name = "ix_notifications_recipient_unread", columnList = "recipient_id, is_read"),
		@Index(name = "ix_notifications_first_follow_lookup", columnList = "event_type, actor_id, recipient_id")
	}
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "event_type", nullable = false, length = 30)
	private NotificationEventType eventType;

	@Column(name = "is_read", nullable = false)
	private boolean isRead;

	@Column(name = "occurred_at", nullable = false, columnDefinition = "timestamptz")
	private Instant occurredAt;

	@Column(name = "last_updated_at", nullable = false, columnDefinition = "timestamptz")
	private Instant lastUpdatedAt;

	@Column(name = "appeal_link", nullable = true, columnDefinition = "text")
	private @Nullable String appealLink;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "recipient_id", nullable = false)
	private @Nullable User recipient;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "actor_id", nullable = true)
	private @Nullable User actor;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "post_id", nullable = true)
	private @Nullable Post post;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "comment_id", nullable = true)
	private @Nullable Comment comment;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "group_id", nullable = true)
	private @Nullable Group group;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "report_id", nullable = true)
	private @Nullable Report report;

	@OneToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "warning_id", nullable = true, unique = true)
	private @Nullable Warning warning;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "ban_id", nullable = true)
	private @Nullable Ban ban;

	@OneToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "appeal_id", nullable = true, unique = true)
	private @Nullable Appeal appeal;

	@OneToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "proposal_id", nullable = true, unique = true)
	private @Nullable Proposal proposal;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "badge_id", nullable = true)
	private @Nullable Badge badge;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "earned_title_id", nullable = true)
	private @Nullable EarnedTitle earnedTitle;

	@OneToMany(mappedBy = "notification", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<CountedUpvoter> countedUpvoters = new ArrayList<>();

	public Notification(
		NotificationEventType eventType,
		boolean isRead,
		Instant occurredAt,
		Instant lastUpdatedAt,
		@Nullable String appealLink,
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
		@Nullable EarnedTitle earnedTitle) {
		Objects.requireNonNull(eventType, "Trường eventType không được trống");
		Objects.requireNonNull(occurredAt, "Trường occurredAt không được trống");
		Objects.requireNonNull(lastUpdatedAt, "Trường lastUpdatedAt không được trống");
		validateRecipient(recipient);
		validateActor(actor);
		validatePost(post);
		validateComment(comment);
		validateGroup(group);
		validateReport(report);
		validateWarning(warning);
		validateBan(ban);
		validateAppeal(appeal);
		validateProposal(proposal);
		validateBadge(badge);
		validateEarnedTitle(earnedTitle);
		this.eventType = eventType;
		this.isRead = isRead;
		this.occurredAt = occurredAt;
		this.lastUpdatedAt = lastUpdatedAt;
		this.appealLink = appealLink;
		changeRecipient(recipient);
		changeActor(actor);
		changePost(post);
		changeComment(comment);
		changeGroup(group);
		changeReport(report);
		changeWarning(warning);
		changeBan(ban);
		changeAppeal(appeal);
		changeProposal(proposal);
		changeBadge(badge);
		changeEarnedTitle(earnedTitle);
	}

	private void validateRecipient(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ recipient không được trống");
		if (value != null) value.getNotificationsByRecipient().size();
		if (recipient != null) recipient.getNotificationsByRecipient().size();
	}

	public boolean referencesRecipient(@Nullable User value) {
		return sameRow(recipient, value, User::getId);
	}

	public void changeRecipient(@Nullable User value) {
		validateRecipient(value);
		if (sameRow(recipient, value, User::getId)) {
			if (value != null) value.linkNotificationsByRecipient(this);
			return;
		}
		User previous = recipient;
		recipient = value;
		if (previous != null) previous.unlinkNotificationsByRecipient(this);
		if (value != null) value.linkNotificationsByRecipient(this);
	}

	private void validateActor(@Nullable User value) {
		if (value != null) value.getNotificationsByActor().size();
		if (actor != null) actor.getNotificationsByActor().size();
	}

	public boolean referencesActor(@Nullable User value) {
		return sameRow(actor, value, User::getId);
	}

	public void changeActor(@Nullable User value) {
		validateActor(value);
		if (sameRow(actor, value, User::getId)) {
			if (value != null) value.linkNotificationsByActor(this);
			return;
		}
		User previous = actor;
		actor = value;
		if (previous != null) previous.unlinkNotificationsByActor(this);
		if (value != null) value.linkNotificationsByActor(this);
	}

	private void validatePost(@Nullable Post value) {
		if (value != null) value.getNotificationsByPost().size();
		if (post != null) post.getNotificationsByPost().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkNotificationsByPost(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkNotificationsByPost(this);
		if (value != null) value.linkNotificationsByPost(this);
	}

	private void validateComment(@Nullable Comment value) {
		if (value != null) value.getNotificationsByComment().size();
		if (comment != null) comment.getNotificationsByComment().size();
	}

	public boolean referencesComment(@Nullable Comment value) {
		return sameRow(comment, value, Comment::getId);
	}

	public void changeComment(@Nullable Comment value) {
		validateComment(value);
		if (sameRow(comment, value, Comment::getId)) {
			if (value != null) value.linkNotificationsByComment(this);
			return;
		}
		Comment previous = comment;
		comment = value;
		if (previous != null) previous.unlinkNotificationsByComment(this);
		if (value != null) value.linkNotificationsByComment(this);
	}

	private void validateGroup(@Nullable Group value) {
		if (value != null) value.getNotificationsByGroup().size();
		if (group != null) group.getNotificationsByGroup().size();
	}

	public boolean referencesGroup(@Nullable Group value) {
		return sameRow(group, value, Group::getId);
	}

	public void changeGroup(@Nullable Group value) {
		validateGroup(value);
		if (sameRow(group, value, Group::getId)) {
			if (value != null) value.linkNotificationsByGroup(this);
			return;
		}
		Group previous = group;
		group = value;
		if (previous != null) previous.unlinkNotificationsByGroup(this);
		if (value != null) value.linkNotificationsByGroup(this);
	}

	private void validateReport(@Nullable Report value) {
		if (value != null) value.getNotificationsByReport().size();
		if (report != null) report.getNotificationsByReport().size();
	}

	public boolean referencesReport(@Nullable Report value) {
		return sameRow(report, value, Report::getId);
	}

	public void changeReport(@Nullable Report value) {
		validateReport(value);
		if (sameRow(report, value, Report::getId)) {
			if (value != null) value.linkNotificationsByReport(this);
			return;
		}
		Report previous = report;
		report = value;
		if (previous != null) previous.unlinkNotificationsByReport(this);
		if (value != null) value.linkNotificationsByReport(this);
	}

	private void validateWarning(@Nullable Warning value) {
		if (value != null && value.getNotificationByWarning() != null && !sameRow(value.getNotificationByWarning(), this, Notification::getId))
		throw new IllegalStateException("Quan hệ notificationByWarning đã có đối tượng khác");
		if (warning != null) warning.getNotificationByWarning();
	}

	public boolean referencesWarning(@Nullable Warning value) {
		return sameRow(warning, value, Warning::getId);
	}

	public void changeWarning(@Nullable Warning value) {
		validateWarning(value);
		if (sameRow(warning, value, Warning::getId)) {
			if (value != null) value.linkNotificationByWarning(this);
			return;
		}
		Warning previous = warning;
		warning = value;
		if (previous != null) previous.unlinkNotificationByWarning(this);
		if (value != null) value.linkNotificationByWarning(this);
	}

	private void validateBan(@Nullable Ban value) {
		if (value != null) value.getNotificationsByBan().size();
		if (ban != null) ban.getNotificationsByBan().size();
	}

	public boolean referencesBan(@Nullable Ban value) {
		return sameRow(ban, value, Ban::getId);
	}

	public void changeBan(@Nullable Ban value) {
		validateBan(value);
		if (sameRow(ban, value, Ban::getId)) {
			if (value != null) value.linkNotificationsByBan(this);
			return;
		}
		Ban previous = ban;
		ban = value;
		if (previous != null) previous.unlinkNotificationsByBan(this);
		if (value != null) value.linkNotificationsByBan(this);
	}

	private void validateAppeal(@Nullable Appeal value) {
		if (value != null && value.getNotificationByAppeal() != null && !sameRow(value.getNotificationByAppeal(), this, Notification::getId))
		throw new IllegalStateException("Quan hệ notificationByAppeal đã có đối tượng khác");
		if (appeal != null) appeal.getNotificationByAppeal();
	}

	public boolean referencesAppeal(@Nullable Appeal value) {
		return sameRow(appeal, value, Appeal::getId);
	}

	public void changeAppeal(@Nullable Appeal value) {
		validateAppeal(value);
		if (sameRow(appeal, value, Appeal::getId)) {
			if (value != null) value.linkNotificationByAppeal(this);
			return;
		}
		Appeal previous = appeal;
		appeal = value;
		if (previous != null) previous.unlinkNotificationByAppeal(this);
		if (value != null) value.linkNotificationByAppeal(this);
	}

	private void validateProposal(@Nullable Proposal value) {
		if (value != null && value.getNotificationByProposal() != null && !sameRow(value.getNotificationByProposal(), this, Notification::getId))
		throw new IllegalStateException("Quan hệ notificationByProposal đã có đối tượng khác");
		if (proposal != null) proposal.getNotificationByProposal();
	}

	public boolean referencesProposal(@Nullable Proposal value) {
		return sameRow(proposal, value, Proposal::getId);
	}

	public void changeProposal(@Nullable Proposal value) {
		validateProposal(value);
		if (sameRow(proposal, value, Proposal::getId)) {
			if (value != null) value.linkNotificationByProposal(this);
			return;
		}
		Proposal previous = proposal;
		proposal = value;
		if (previous != null) previous.unlinkNotificationByProposal(this);
		if (value != null) value.linkNotificationByProposal(this);
	}

	private void validateBadge(@Nullable Badge value) {
		if (value != null) value.getNotificationsByBadge().size();
		if (badge != null) badge.getNotificationsByBadge().size();
	}

	public boolean referencesBadge(@Nullable Badge value) {
		return sameRow(badge, value, Badge::getId);
	}

	public void changeBadge(@Nullable Badge value) {
		validateBadge(value);
		if (sameRow(badge, value, Badge::getId)) {
			if (value != null) value.linkNotificationsByBadge(this);
			return;
		}
		Badge previous = badge;
		badge = value;
		if (previous != null) previous.unlinkNotificationsByBadge(this);
		if (value != null) value.linkNotificationsByBadge(this);
	}

	private void validateEarnedTitle(@Nullable EarnedTitle value) {
		if (value != null) value.getNotificationsByEarnedTitle().size();
		if (earnedTitle != null) earnedTitle.getNotificationsByEarnedTitle().size();
	}

	public boolean referencesEarnedTitle(@Nullable EarnedTitle value) {
		return sameRow(earnedTitle, value, EarnedTitle::getId);
	}

	public void changeEarnedTitle(@Nullable EarnedTitle value) {
		validateEarnedTitle(value);
		if (sameRow(earnedTitle, value, EarnedTitle::getId)) {
			if (value != null) value.linkNotificationsByEarnedTitle(this);
			return;
		}
		EarnedTitle previous = earnedTitle;
		earnedTitle = value;
		if (previous != null) previous.unlinkNotificationsByEarnedTitle(this);
		if (value != null) value.linkNotificationsByEarnedTitle(this);
	}

	public List<CountedUpvoter> getCountedUpvoters() {
		return Collections.unmodifiableList(countedUpvoters);
	}

	public void addToCountedUpvoters(CountedUpvoter value) {
		Objects.requireNonNull(value).changeNotification(this);
	}

	public void removeFromCountedUpvoters(CountedUpvoter value) {
		Objects.requireNonNull(value);
		if (value.referencesNotification(this)) value.changeNotification(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkCountedUpvoters(CountedUpvoter value) {
		Objects.requireNonNull(value);
		if (!value.referencesNotification(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (countedUpvoters.stream().noneMatch(item -> sameRow(item, value, CountedUpvoter::getId))) countedUpvoters.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkCountedUpvoters(CountedUpvoter value) {
		Objects.requireNonNull(value);
		if (value.referencesNotification(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (countedUpvoters.stream().anyMatch(item -> sameRow(item, value, CountedUpvoter::getId) && item.referencesNotification(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		countedUpvoters.removeIf(item -> sameRow(item, value, CountedUpvoter::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	public void bumpUnread(Instant now) {
		this.isRead = false;
		this.lastUpdatedAt = Objects.requireNonNull(now);
	}

	/**
	 * Creates a Notification attaching FK references directly without hydrating inverse collections.
	 */
	public static Notification create(
		NotificationEventType eventType,
		boolean isRead,
		Instant occurredAt,
		Instant lastUpdatedAt,
		@Nullable String appealLink,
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
		@Nullable EarnedTitle earnedTitle) {
		Notification notice = new Notification();
		notice.eventType = Objects.requireNonNull(eventType, "Trường eventType không được trống");
		notice.isRead = isRead;
		notice.occurredAt = Objects.requireNonNull(occurredAt, "Trường occurredAt không được trống");
		notice.lastUpdatedAt = Objects.requireNonNull(lastUpdatedAt, "Trường lastUpdatedAt không được trống");
		notice.appealLink = appealLink;
		notice.recipient = Objects.requireNonNull(recipient, "Quan hệ recipient không được trống");
		notice.actor = actor;
		notice.post = post;
		notice.comment = comment;
		notice.group = group;
		notice.report = report;
		notice.warning = warning;
		notice.ban = ban;
		notice.appeal = appeal;
		notice.proposal = proposal;
		notice.badge = badge;
		notice.earnedTitle = earnedTitle;
		return notice;
	}

	/** Marks this notification as read without modifying occurredAt or lastUpdatedAt. */
	public boolean markRead() {
		if (this.isRead) {
			return false;
		}
		this.isRead = true;
		return true;
	}

	/** Appends a distinct upvoter inside an open fixed window while preserving occurredAt. */
	public void appendGroupedUpvote(User latestActor, Instant now) {
		this.actor = Objects.requireNonNull(latestActor, "Quan hệ actor không được trống");
		this.lastUpdatedAt = Objects.requireNonNull(now, "Trường lastUpdatedAt không được trống");
		this.isRead = false;
	}
}
