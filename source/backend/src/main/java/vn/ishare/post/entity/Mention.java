package vn.ishare.post.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "mentions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Mention {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "notified_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant notifiedAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "mentioned_user_id", nullable = false)
	private @Nullable User mentionedUser;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "post_id", nullable = true)
	private @Nullable Post post;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "comment_id", nullable = true)
	private @Nullable Comment comment;

	public Mention(
		@Nullable Instant notifiedAt,
		User mentionedUser,
		@Nullable Post post,
		@Nullable Comment comment) {
		validateMentionedUser(mentionedUser);
		validatePost(post);
		validateComment(comment);
		this.notifiedAt = notifiedAt;
		changeMentionedUser(mentionedUser);
		changePost(post);
		changeComment(comment);
	}

	private void validateMentionedUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ mentionedUser không được trống");
		if (value != null) value.getMentionsByMentionedUser().size();
		if (mentionedUser != null) mentionedUser.getMentionsByMentionedUser().size();
	}

	public boolean referencesMentionedUser(@Nullable User value) {
		return sameRow(mentionedUser, value, User::getId);
	}

	public void changeMentionedUser(@Nullable User value) {
		validateMentionedUser(value);
		if (sameRow(mentionedUser, value, User::getId)) {
			if (value != null) value.linkMentionsByMentionedUser(this);
			return;
		}
		User previous = mentionedUser;
		mentionedUser = value;
		if (previous != null) previous.unlinkMentionsByMentionedUser(this);
		if (value != null) value.linkMentionsByMentionedUser(this);
	}

	private void validatePost(@Nullable Post value) {
		if (value != null) value.getMentions().size();
		if (post != null) post.getMentions().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkMentions(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkMentions(this);
		if (value != null) value.linkMentions(this);
	}

	private void validateComment(@Nullable Comment value) {
		if (value != null) value.getMentions().size();
		if (comment != null) comment.getMentions().size();
	}

	public boolean referencesComment(@Nullable Comment value) {
		return sameRow(comment, value, Comment::getId);
	}

	public void changeComment(@Nullable Comment value) {
		validateComment(value);
		if (sameRow(comment, value, Comment::getId)) {
			if (value != null) value.linkMentions(this);
			return;
		}
		Comment previous = comment;
		comment = value;
		if (previous != null) previous.unlinkMentions(this);
		if (value != null) value.linkMentions(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	/** Creates a post mention without initializing inverse collections. */
	public static Mention forPost(User mentionedUser, Post post) {
		Objects.requireNonNull(mentionedUser);
		Objects.requireNonNull(post);
		Mention m = new Mention();
		m.mentionedUser = mentionedUser;
		m.post = post;
		return m;
	}

	/** Creates a comment mention without initializing inverse collections. */
	public static Mention forComment(User mentionedUser, Comment comment) {
		Objects.requireNonNull(mentionedUser);
		Objects.requireNonNull(comment);
		Mention m = new Mention();
		m.mentionedUser = mentionedUser;
		m.comment = comment;
		return m;
	}

	public void markNotified(Instant now) {
		if (this.notifiedAt == null) {
			this.notifiedAt = Objects.requireNonNull(now);
		}
	}
}
