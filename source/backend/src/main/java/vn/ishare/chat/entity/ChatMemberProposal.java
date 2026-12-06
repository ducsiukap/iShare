package vn.ishare.chat.entity;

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
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.chat.entity.Conversation;
import vn.ishare.chat.enums.ChatRequestStatus;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "chat_member_proposals")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMemberProposal {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private ChatRequestStatus status;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz")
	private Instant createdAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "conversation_id", nullable = false)
	private @Nullable Conversation conversation;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "proposed_user_id", nullable = false)
	private @Nullable User proposedUser;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "proposer_id", nullable = false)
	private @Nullable User proposer;

	public ChatMemberProposal(
		ChatRequestStatus status,
		Instant createdAt,
		Conversation conversation,
		User proposedUser,
		User proposer) {
		Objects.requireNonNull(status, "Trường status không được trống");
		Objects.requireNonNull(createdAt, "Trường createdAt không được trống");
		validateConversation(conversation);
		validateProposedUser(proposedUser);
		validateProposer(proposer);
		this.status = status;
		this.createdAt = createdAt;
		changeConversation(conversation);
		changeProposedUser(proposedUser);
		changeProposer(proposer);
	}

	private void validateConversation(@Nullable Conversation value) {
		Objects.requireNonNull(value, "Quan hệ conversation không được trống");
		if (value != null) value.getMemberProposals().size();
		if (conversation != null) conversation.getMemberProposals().size();
	}

	public boolean referencesConversation(@Nullable Conversation value) {
		return sameRow(conversation, value, Conversation::getId);
	}

	public void changeConversation(@Nullable Conversation value) {
		validateConversation(value);
		if (sameRow(conversation, value, Conversation::getId)) {
			if (value != null) value.linkMemberProposals(this);
			return;
		}
		Conversation previous = conversation;
		conversation = value;
		if (previous != null) previous.unlinkMemberProposals(this);
		if (value != null) value.linkMemberProposals(this);
	}

	private void validateProposedUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ proposedUser không được trống");
		if (value != null) value.getChatMemberProposalsByProposedUser().size();
		if (proposedUser != null) proposedUser.getChatMemberProposalsByProposedUser().size();
	}

	public boolean referencesProposedUser(@Nullable User value) {
		return sameRow(proposedUser, value, User::getId);
	}

	public void changeProposedUser(@Nullable User value) {
		validateProposedUser(value);
		if (sameRow(proposedUser, value, User::getId)) {
			if (value != null) value.linkChatMemberProposalsByProposedUser(this);
			return;
		}
		User previous = proposedUser;
		proposedUser = value;
		if (previous != null) previous.unlinkChatMemberProposalsByProposedUser(this);
		if (value != null) value.linkChatMemberProposalsByProposedUser(this);
	}

	private void validateProposer(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ proposer không được trống");
		if (value != null) value.getChatMemberProposalsByProposer().size();
		if (proposer != null) proposer.getChatMemberProposalsByProposer().size();
	}

	public boolean referencesProposer(@Nullable User value) {
		return sameRow(proposer, value, User::getId);
	}

	public void changeProposer(@Nullable User value) {
		validateProposer(value);
		if (sameRow(proposer, value, User::getId)) {
			if (value != null) value.linkChatMemberProposalsByProposer(this);
			return;
		}
		User previous = proposer;
		proposer = value;
		if (previous != null) previous.unlinkChatMemberProposalsByProposer(this);
		if (value != null) value.linkChatMemberProposalsByProposer(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
