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
@Table(name = "chat_join_requests")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatJoinRequest {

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
	@JoinColumn(name = "requester_id", nullable = false)
	private @Nullable User requester;

	public ChatJoinRequest(
		ChatRequestStatus status,
		Instant createdAt,
		Conversation conversation,
		User requester) {
		Objects.requireNonNull(status, "Trường status không được trống");
		Objects.requireNonNull(createdAt, "Trường createdAt không được trống");
		validateConversation(conversation);
		validateRequester(requester);
		this.status = status;
		this.createdAt = createdAt;
		changeConversation(conversation);
		changeRequester(requester);
	}

	private void validateConversation(@Nullable Conversation value) {
		Objects.requireNonNull(value, "Quan hệ conversation không được trống");
		if (value != null) value.getChatJoinRequests().size();
		if (conversation != null) conversation.getChatJoinRequests().size();
	}

	public boolean referencesConversation(@Nullable Conversation value) {
		return sameRow(conversation, value, Conversation::getId);
	}

	public void changeConversation(@Nullable Conversation value) {
		validateConversation(value);
		if (sameRow(conversation, value, Conversation::getId)) {
			if (value != null) value.linkChatJoinRequests(this);
			return;
		}
		Conversation previous = conversation;
		conversation = value;
		if (previous != null) previous.unlinkChatJoinRequests(this);
		if (value != null) value.linkChatJoinRequests(this);
	}

	private void validateRequester(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ requester không được trống");
		if (value != null) value.getChatJoinRequestsByRequester().size();
		if (requester != null) requester.getChatJoinRequestsByRequester().size();
	}

	public boolean referencesRequester(@Nullable User value) {
		return sameRow(requester, value, User::getId);
	}

	public void changeRequester(@Nullable User value) {
		validateRequester(value);
		if (sameRow(requester, value, User::getId)) {
			if (value != null) value.linkChatJoinRequestsByRequester(this);
			return;
		}
		User previous = requester;
		requester = value;
		if (previous != null) previous.unlinkChatJoinRequestsByRequester(this);
		if (value != null) value.linkChatJoinRequestsByRequester(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
