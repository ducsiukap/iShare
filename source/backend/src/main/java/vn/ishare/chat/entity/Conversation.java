package vn.ishare.chat.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.chat.entity.ChatJoinRequest;
import vn.ishare.chat.entity.ChatMemberProposal;
import vn.ishare.chat.entity.ConversationMember;
import vn.ishare.chat.entity.Message;
import vn.ishare.chat.enums.ConversationType;
import vn.ishare.notification.entity.MutedConversation;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "conversations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Conversation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "type", nullable = false, length = 30)
	private ConversationType type;

	@Column(name = "name", nullable = true, length = 100)
	private @Nullable String name;

	@Column(name = "is_approval_on", nullable = true)
	private @Nullable Boolean isApprovalOn;

	@Column(name = "invite_link", nullable = true, unique = true, columnDefinition = "text")
	private @Nullable String inviteLink;

	@OneToMany(mappedBy = "conversation", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<MutedConversation> mutedConversationsByConversation = new ArrayList<>();

	@OneToMany(mappedBy = "conversation", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ConversationMember> members = new ArrayList<>();

	@OneToMany(mappedBy = "conversation", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Message> messages = new ArrayList<>();

	@OneToMany(mappedBy = "conversation", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ChatMemberProposal> memberProposals = new ArrayList<>();

	@OneToMany(mappedBy = "conversation", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ChatJoinRequest> chatJoinRequests = new ArrayList<>();

	public Conversation(
		ConversationType type,
		@Nullable String name,
		@Nullable Boolean isApprovalOn,
		@Nullable String inviteLink) {
		Objects.requireNonNull(type, "Trường type không được trống");
		this.type = type;
		this.name = name;
		this.isApprovalOn = isApprovalOn;
		this.inviteLink = inviteLink;
	}

	public boolean isDirect() {
		return type == ConversationType.DIRECT;
	}

	public List<MutedConversation> getMutedConversationsByConversation() {
		return Collections.unmodifiableList(mutedConversationsByConversation);
	}

	public void addToMutedConversationsByConversation(MutedConversation value) {
		Objects.requireNonNull(value).changeConversation(this);
	}

	public void removeFromMutedConversationsByConversation(MutedConversation value) {
		Objects.requireNonNull(value);
		if (value.referencesConversation(this)) value.changeConversation(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkMutedConversationsByConversation(MutedConversation value) {
		Objects.requireNonNull(value);
		if (!value.referencesConversation(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mutedConversationsByConversation.stream().noneMatch(item -> sameRow(item, value, MutedConversation::getId))) mutedConversationsByConversation.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMutedConversationsByConversation(MutedConversation value) {
		Objects.requireNonNull(value);
		if (value.referencesConversation(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mutedConversationsByConversation.stream().anyMatch(item -> sameRow(item, value, MutedConversation::getId) && item.referencesConversation(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		mutedConversationsByConversation.removeIf(item -> sameRow(item, value, MutedConversation::getId));
	}

	public List<ConversationMember> getMembers() {
		return Collections.unmodifiableList(members);
	}

	public void addToMembers(ConversationMember value) {
		Objects.requireNonNull(value).changeConversation(this);
	}

	public void removeFromMembers(ConversationMember value) {
		Objects.requireNonNull(value);
		if (value.referencesConversation(this)) value.changeConversation(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkMembers(ConversationMember value) {
		Objects.requireNonNull(value);
		if (!value.referencesConversation(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (members.stream().noneMatch(item -> sameRow(item, value, ConversationMember::getId))) members.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMembers(ConversationMember value) {
		Objects.requireNonNull(value);
		if (value.referencesConversation(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (members.stream().anyMatch(item -> sameRow(item, value, ConversationMember::getId) && item.referencesConversation(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		members.removeIf(item -> sameRow(item, value, ConversationMember::getId));
	}

	public List<Message> getMessages() {
		return Collections.unmodifiableList(messages);
	}

	public void addToMessages(Message value) {
		Objects.requireNonNull(value).changeConversation(this);
	}

	public void removeFromMessages(Message value) {
		Objects.requireNonNull(value);
		if (value.referencesConversation(this)) value.changeConversation(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkMessages(Message value) {
		Objects.requireNonNull(value);
		if (!value.referencesConversation(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (messages.stream().noneMatch(item -> sameRow(item, value, Message::getId))) messages.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMessages(Message value) {
		Objects.requireNonNull(value);
		if (value.referencesConversation(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (messages.stream().anyMatch(item -> sameRow(item, value, Message::getId) && item.referencesConversation(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		messages.removeIf(item -> sameRow(item, value, Message::getId));
	}

	public List<ChatMemberProposal> getMemberProposals() {
		return Collections.unmodifiableList(memberProposals);
	}

	public void addToMemberProposals(ChatMemberProposal value) {
		Objects.requireNonNull(value).changeConversation(this);
	}

	public void removeFromMemberProposals(ChatMemberProposal value) {
		Objects.requireNonNull(value);
		if (value.referencesConversation(this)) value.changeConversation(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkMemberProposals(ChatMemberProposal value) {
		Objects.requireNonNull(value);
		if (!value.referencesConversation(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (memberProposals.stream().noneMatch(item -> sameRow(item, value, ChatMemberProposal::getId))) memberProposals.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMemberProposals(ChatMemberProposal value) {
		Objects.requireNonNull(value);
		if (value.referencesConversation(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (memberProposals.stream().anyMatch(item -> sameRow(item, value, ChatMemberProposal::getId) && item.referencesConversation(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		memberProposals.removeIf(item -> sameRow(item, value, ChatMemberProposal::getId));
	}

	public List<ChatJoinRequest> getChatJoinRequests() {
		return Collections.unmodifiableList(chatJoinRequests);
	}

	public void addToChatJoinRequests(ChatJoinRequest value) {
		Objects.requireNonNull(value).changeConversation(this);
	}

	public void removeFromChatJoinRequests(ChatJoinRequest value) {
		Objects.requireNonNull(value);
		if (value.referencesConversation(this)) value.changeConversation(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkChatJoinRequests(ChatJoinRequest value) {
		Objects.requireNonNull(value);
		if (!value.referencesConversation(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (chatJoinRequests.stream().noneMatch(item -> sameRow(item, value, ChatJoinRequest::getId))) chatJoinRequests.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkChatJoinRequests(ChatJoinRequest value) {
		Objects.requireNonNull(value);
		if (value.referencesConversation(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (chatJoinRequests.stream().anyMatch(item -> sameRow(item, value, ChatJoinRequest::getId) && item.referencesConversation(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		chatJoinRequests.removeIf(item -> sameRow(item, value, ChatJoinRequest::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
