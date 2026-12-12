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
import vn.ishare.chat.entity.Message;
import vn.ishare.chat.enums.ChatRole;
import vn.ishare.chat.enums.ConversationMemberStatus;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "conversation_members")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConversationMember {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "role", nullable = true, length = 30)
	private @Nullable ChatRole role;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private ConversationMemberStatus status;

	@Column(name = "left_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant leftAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private @Nullable User user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "conversation_id", nullable = false)
	private @Nullable Conversation conversation;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "last_read_message_id", nullable = true)
	private @Nullable Message lastReadMessage;

	public ConversationMember(
		@Nullable ChatRole role,
		ConversationMemberStatus status,
		@Nullable Instant leftAt,
		User user,
		Conversation conversation,
		@Nullable Message lastReadMessage) {
		Objects.requireNonNull(status, "Trường status không được trống");
		validateUser(user);
		validateConversation(conversation);
		validateLastReadMessage(lastReadMessage);
		this.role = role;
		this.status = status;
		this.leftAt = leftAt;
		changeUser(user);
		changeConversation(conversation);
		changeLastReadMessage(lastReadMessage);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null) value.getConversationMembersByUser().size();
		if (user != null) user.getConversationMembersByUser().size();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null) value.linkConversationMembersByUser(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null) previous.unlinkConversationMembersByUser(this);
		if (value != null) value.linkConversationMembersByUser(this);
	}

	private void validateConversation(@Nullable Conversation value) {
		Objects.requireNonNull(value, "Quan hệ conversation không được trống");
		if (value != null) value.getMembers().size();
		if (conversation != null) conversation.getMembers().size();
	}

	public boolean referencesConversation(@Nullable Conversation value) {
		return sameRow(conversation, value, Conversation::getId);
	}

	public void changeConversation(@Nullable Conversation value) {
		validateConversation(value);
		if (sameRow(conversation, value, Conversation::getId)) {
			if (value != null) value.linkMembers(this);
			return;
		}
		Conversation previous = conversation;
		conversation = value;
		if (previous != null) previous.unlinkMembers(this);
		if (value != null) value.linkMembers(this);
	}

	private void validateLastReadMessage(@Nullable Message value) {
		if (value != null) value.getConversationMembersByLastReadMessage().size();
		if (lastReadMessage != null) lastReadMessage.getConversationMembersByLastReadMessage().size();
	}

	public boolean referencesLastReadMessage(@Nullable Message value) {
		return sameRow(lastReadMessage, value, Message::getId);
	}

	public void changeLastReadMessage(@Nullable Message value) {
		validateLastReadMessage(value);
		if (sameRow(lastReadMessage, value, Message::getId)) {
			if (value != null) value.linkConversationMembersByLastReadMessage(this);
			return;
		}
		Message previous = lastReadMessage;
		lastReadMessage = value;
		if (previous != null) previous.unlinkConversationMembersByLastReadMessage(this);
		if (value != null) value.linkConversationMembersByLastReadMessage(this);
	}

	public boolean isActive() {
		return status == ConversationMemberStatus.ACTIVE;
	}

	/** BR-M16-13: the read marker only moves forward. Returns whether it moved. */
	public boolean advanceLastRead(Message message) {
		Objects.requireNonNull(message);
		Long newId = Objects.requireNonNull(message.getId(), "Tin nhắn phải được lưu trước khi đọc");
		Long currentId = lastReadMessage == null ? null : lastReadMessage.getId();
		if (currentId != null && currentId >= newId) return false;
		changeLastReadMessage(message);
		return true;
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
