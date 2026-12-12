package vn.ishare.chat.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.chat.entity.Conversation;
import vn.ishare.chat.entity.ConversationMember;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "messages", indexes = {
	@Index(name = "ix_messages_conversation_sent_at", columnList = "conversation_id, sent_at, id"),
	@Index(name = "ix_messages_conversation_sender_sent_at", columnList = "conversation_id, sender_id, sent_at")
})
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

	/** BR-M16-08: a message holds 1..1000 words of text. */
	public static final int MAX_WORDS = 1000;

	/**
	 * Builds a new message without the bidirectional helpers: they would initialize every message of
	 * the conversation and every message of the sender. The inverse lists stay unsynchronized, which
	 * is safe for a write that commits right after and is never read back through those lists.
	 */
	public static Message create(Conversation conversation, User sender, String content, Instant sentAt) {
		Objects.requireNonNull(conversation, "Quan hệ conversation không được trống");
		Objects.requireNonNull(sender, "Quan hệ sender không được trống");
		Objects.requireNonNull(sentAt, "Trường sentAt không được trống");
		if (content == null || content.isBlank()) throw invalidContent("Tin nhắn không được để trống.");
		if (countWords(content) > MAX_WORDS) {
			throw invalidContent("Tin nhắn dài hơn 1.000 từ. Bạn rút gọn rồi gửi lại.");
		}
		Message message = new Message();
		message.content = content;
		message.sentAt = sentAt;
		message.isRecalled = false;
		message.conversation = conversation;
		message.sender = sender;
		return message;
	}

	/** Words are runs of non-whitespace characters. */
	public static int countWords(String text) {
		int words = 0;
		boolean inWord = false;
		for (int i = 0; i < text.length(); ) {
			int codePoint = text.codePointAt(i);
			i += Character.charCount(codePoint);
			if (Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)) {
				inWord = false;
			} else if (!inWord) {
				inWord = true;
				words++;
			}
		}
		return words;
	}

	private static BusinessException invalidContent(String message) {
		return new BusinessException(CommonErrorCode.VALIDATION_FAILED, message)
			.with("errors", java.util.List.of(Map.of("field", "content", "message", message)));
	}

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
