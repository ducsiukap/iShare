package vn.ishare.administration.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.administration.enums.ProposalStatus;
import vn.ishare.administration.enums.ProposalType;
import vn.ishare.notification.entity.Notification;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "proposals")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Proposal {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "type", nullable = false, length = 30)
	private ProposalType type;

	@Column(name = "sent_at", nullable = false, columnDefinition = "timestamptz")
	private Instant sentAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private ProposalStatus status;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "sender_id", nullable = false)
	private @Nullable User sender;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "nominee_id", nullable = false)
	private @Nullable User nominee;

	@OneToOne(mappedBy = "proposal", fetch = FetchType.LAZY)
	private @Nullable Notification notificationByProposal;

	public Proposal(
		ProposalType type,
		Instant sentAt,
		ProposalStatus status,
		User sender,
		User nominee) {
		Objects.requireNonNull(type, "Trường type không được trống");
		Objects.requireNonNull(sentAt, "Trường sentAt không được trống");
		Objects.requireNonNull(status, "Trường status không được trống");
		validateSender(sender);
		validateNominee(nominee);
		this.type = type;
		this.sentAt = sentAt;
		this.status = status;
		changeSender(sender);
		changeNominee(nominee);
	}

	private void validateSender(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ sender không được trống");
		if (value != null) value.getProposalsBySender().size();
		if (sender != null) sender.getProposalsBySender().size();
	}

	public boolean referencesSender(@Nullable User value) {
		return sameRow(sender, value, User::getId);
	}

	public void changeSender(@Nullable User value) {
		validateSender(value);
		if (sameRow(sender, value, User::getId)) {
			if (value != null) value.linkProposalsBySender(this);
			return;
		}
		User previous = sender;
		sender = value;
		if (previous != null) previous.unlinkProposalsBySender(this);
		if (value != null) value.linkProposalsBySender(this);
	}

	private void validateNominee(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ nominee không được trống");
		if (value != null) value.getProposalsByNominee().size();
		if (nominee != null) nominee.getProposalsByNominee().size();
	}

	public boolean referencesNominee(@Nullable User value) {
		return sameRow(nominee, value, User::getId);
	}

	public void changeNominee(@Nullable User value) {
		validateNominee(value);
		if (sameRow(nominee, value, User::getId)) {
			if (value != null) value.linkProposalsByNominee(this);
			return;
		}
		User previous = nominee;
		nominee = value;
		if (previous != null) previous.unlinkProposalsByNominee(this);
		if (value != null) value.linkProposalsByNominee(this);
	}

	public void changeNotificationByProposal(@Nullable Notification value) {
		if (value != null) {
			value.changeProposal(this);
		} else if (notificationByProposal != null) {
			notificationByProposal.changeProposal(null);
		}
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkNotificationByProposal(Notification value) {
		Objects.requireNonNull(value);
		if (!value.referencesProposal(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationByProposal != null && !sameRow(notificationByProposal, value, Notification::getId))
			throw new IllegalStateException("Quan hệ notificationByProposal đã có đối tượng khác");
		notificationByProposal = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkNotificationByProposal(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesProposal(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationByProposal != null && sameRow(notificationByProposal, value, Notification::getId) && notificationByProposal.referencesProposal(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(notificationByProposal, value, Notification::getId)) notificationByProposal = null;
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
