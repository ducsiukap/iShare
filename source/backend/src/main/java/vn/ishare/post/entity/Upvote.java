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
@Table(name = "upvotes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Upvote {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "upvoted_at", nullable = false, columnDefinition = "timestamptz")
	private Instant upvotedAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "upvoter_id", nullable = true)
	private @Nullable User upvoter;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "post_id", nullable = true)
	private @Nullable Post post;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "comment_id", nullable = true)
	private @Nullable Comment comment;

	public Upvote(
		Instant upvotedAt,
		@Nullable User upvoter,
		@Nullable Post post,
		@Nullable Comment comment) {
		Objects.requireNonNull(upvotedAt, "Trường upvotedAt không được trống");
		validateUpvoter(upvoter);
		validatePost(post);
		validateComment(comment);
		this.upvotedAt = upvotedAt;
		changeUpvoter(upvoter);
		changePost(post);
		changeComment(comment);
	}

	private void validateUpvoter(@Nullable User value) {
		if (value != null) value.getUpvotesByUpvoter().size();
		if (upvoter != null) upvoter.getUpvotesByUpvoter().size();
	}

	public boolean referencesUpvoter(@Nullable User value) {
		return sameRow(upvoter, value, User::getId);
	}

	public void changeUpvoter(@Nullable User value) {
		validateUpvoter(value);
		if (sameRow(upvoter, value, User::getId)) {
			if (value != null) value.linkUpvotesByUpvoter(this);
			return;
		}
		User previous = upvoter;
		upvoter = value;
		if (previous != null) previous.unlinkUpvotesByUpvoter(this);
		if (value != null) value.linkUpvotesByUpvoter(this);
	}

	private void validatePost(@Nullable Post value) {
		if (value != null) value.getUpvotes().size();
		if (post != null) post.getUpvotes().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkUpvotes(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkUpvotes(this);
		if (value != null) value.linkUpvotes(this);
	}

	private void validateComment(@Nullable Comment value) {
		if (value != null) value.getUpvotes().size();
		if (comment != null) comment.getUpvotes().size();
	}

	public boolean referencesComment(@Nullable Comment value) {
		return sameRow(comment, value, Comment::getId);
	}

	public void changeComment(@Nullable Comment value) {
		validateComment(value);
		if (sameRow(comment, value, Comment::getId)) {
			if (value != null) value.linkUpvotes(this);
			return;
		}
		Comment previous = comment;
		comment = value;
		if (previous != null) previous.unlinkUpvotes(this);
		if (value != null) value.linkUpvotes(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	/** Creates a post upvote without initializing inverse collections on User or Post. */
	public static Upvote forPost(Instant upvotedAt, User upvoter, Post post) {
		Objects.requireNonNull(upvotedAt);
		Objects.requireNonNull(upvoter);
		Objects.requireNonNull(post);
		Upvote u = new Upvote();
		u.upvotedAt = upvotedAt;
		u.upvoter = upvoter;
		u.post = post;
		return u;
	}

	/** Creates a comment upvote without initializing inverse collections on User or Comment. */
	public static Upvote forComment(Instant upvotedAt, User upvoter, Comment comment) {
		Objects.requireNonNull(upvotedAt);
		Objects.requireNonNull(upvoter);
		Objects.requireNonNull(comment);
		Upvote u = new Upvote();
		u.upvotedAt = upvotedAt;
		u.upvoter = upvoter;
		u.comment = comment;
		return u;
	}
}
