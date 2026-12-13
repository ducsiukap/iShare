package vn.ishare.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.chat.entity.Conversation;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(
	name = "muted_conversations",
	uniqueConstraints = @UniqueConstraint(
		name = "ux_muted_conversations_user_conv",
		columnNames = {"user_id", "conversation_id"}
	)
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MutedConversation {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private @Nullable User user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "conversation_id", nullable = false)
	private @Nullable Conversation conversation;

	public MutedConversation(
		User user,
		Conversation conversation) {
		validateUser(user);
		validateConversation(conversation);
		changeUser(user);
		changeConversation(conversation);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null) value.getMutedConversations().size();
		if (user != null) user.getMutedConversations().size();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null) value.linkMutedConversations(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null) previous.unlinkMutedConversations(this);
		if (value != null) value.linkMutedConversations(this);
	}

	private void validateConversation(@Nullable Conversation value) {
		Objects.requireNonNull(value, "Quan hệ conversation không được trống");
		if (value != null) value.getMutedConversationsByConversation().size();
		if (conversation != null) conversation.getMutedConversationsByConversation().size();
	}

	public boolean referencesConversation(@Nullable Conversation value) {
		return sameRow(conversation, value, Conversation::getId);
	}

	public void changeConversation(@Nullable Conversation value) {
		validateConversation(value);
		if (sameRow(conversation, value, Conversation::getId)) {
			if (value != null) value.linkMutedConversationsByConversation(this);
			return;
		}
		Conversation previous = conversation;
		conversation = value;
		if (previous != null) previous.unlinkMutedConversationsByConversation(this);
		if (value != null) value.linkMutedConversationsByConversation(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	/** Creates a MutedConversation without hydrating inverse collections. */
	public static MutedConversation create(User user, Conversation conversation) {
		MutedConversation entity = new MutedConversation();
		entity.user = Objects.requireNonNull(user, "Quan hệ user không được trống");
		entity.conversation = Objects.requireNonNull(conversation, "Quan hệ conversation không được trống");
		return entity;
	}
}
