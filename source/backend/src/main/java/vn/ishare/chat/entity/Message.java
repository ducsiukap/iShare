package vn.ishare.chat.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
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
import vn.ishare.chat.entity.Conversation;
import vn.ishare.chat.entity.ConversationMember;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "messages")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Message {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "content", nullable = false, columnDefinition = "text")
	private String content;

	@Column(name = "sent_at", nullable = false, columnDefinition = "timestamptz")
	private Instant sentAt;

	@Column(name = "is_recalled", nullable = false)
	private boolean isRecalled;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "conversation_id", nullable = false)
	private @Nullable Conversation conversation;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "sender_id", nullable = false)
	private @Nullable User sender;

	@OneToMany(mappedBy = "lastReadMessage", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ConversationMember> conversationMembersByLastReadMessage = new ArrayList<>();

	public Message(
		String content,
		Instant sentAt,
		boolean isRecalled,
		Conversation conversation,
		User sender) {
		Objects.requireNonNull(content, "Trường content không được trống");
		Objects.requireNonNull(sentAt, "Trường sentAt không được trống");
		validateConversation(conversation);
		validateSender(sender);
		this.content = content;
		this.sentAt = sentAt;
		this.isRecalled = isRecalled;
		changeConversation(conversation);
		changeSender(sender);
	}

	private void validateConversation(@Nullable Conversation value) {
		Objects.requireNonNull(value, "Quan hệ conversation không được trống");
		if (value != null) value.getMessages().size();
		if (conversation != null) conversation.getMessages().size();
	}

	public boolean referencesConversation(@Nullable Conversation value) {
		return sameRow(conversation, value, Conversation::getId);
	}

	public void changeConversation(@Nullable Conversation value) {
		validateConversation(value);
		if (sameRow(conversation, value, Conversation::getId)) {
			if (value != null) value.linkMessages(this);
			return;
		}
		Conversation previous = conversation;
		conversation = value;
		if (previous != null) previous.unlinkMessages(this);
		if (value != null) value.linkMessages(this);
	}

	private void validateSender(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ sender không được trống");
		if (value != null) value.getMessagesBySender().size();
		if (sender != null) sender.getMessagesBySender().size();
	}

	public boolean referencesSender(@Nullable User value) {
		return sameRow(sender, value, User::getId);
	}

	public void changeSender(@Nullable User value) {
		validateSender(value);
		if (sameRow(sender, value, User::getId)) {
			if (value != null) value.linkMessagesBySender(this);
			return;
		}
		User previous = sender;
		sender = value;
		if (previous != null) previous.unlinkMessagesBySender(this);
		if (value != null) value.linkMessagesBySender(this);
	}

	public List<ConversationMember> getConversationMembersByLastReadMessage() {
		return Collections.unmodifiableList(conversationMembersByLastReadMessage);
	}

	public void addToConversationMembersByLastReadMessage(ConversationMember value) {
		Objects.requireNonNull(value).changeLastReadMessage(this);
	}

	public void removeFromConversationMembersByLastReadMessage(ConversationMember value) {
		Objects.requireNonNull(value);
		if (value.referencesLastReadMessage(this)) value.changeLastReadMessage(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkConversationMembersByLastReadMessage(ConversationMember value) {
		Objects.requireNonNull(value);
		if (!value.referencesLastReadMessage(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (conversationMembersByLastReadMessage.stream().noneMatch(item -> sameRow(item, value, ConversationMember::getId))) conversationMembersByLastReadMessage.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkConversationMembersByLastReadMessage(ConversationMember value) {
		Objects.requireNonNull(value);
		if (value.referencesLastReadMessage(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (conversationMembersByLastReadMessage.stream().anyMatch(item -> sameRow(item, value, ConversationMember::getId) && item.referencesLastReadMessage(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		conversationMembersByLastReadMessage.removeIf(item -> sameRow(item, value, ConversationMember::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
