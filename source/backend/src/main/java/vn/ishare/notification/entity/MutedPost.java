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
import vn.ishare.post.entity.Post;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(
	name = "muted_posts",
	uniqueConstraints = @UniqueConstraint(
		name = "ux_muted_posts_user_post",
		columnNames = {"user_id", "post_id"}
	)
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MutedPost {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private @Nullable User user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "post_id", nullable = false)
	private @Nullable Post post;

	public MutedPost(
		User user,
		Post post) {
		validateUser(user);
		validatePost(post);
		changeUser(user);
		changePost(post);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null) value.getMutedPosts().size();
		if (user != null) user.getMutedPosts().size();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null) value.linkMutedPosts(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null) previous.unlinkMutedPosts(this);
		if (value != null) value.linkMutedPosts(this);
	}

	private void validatePost(@Nullable Post value) {
		Objects.requireNonNull(value, "Quan hệ post không được trống");
		if (value != null) value.getMutedPostsByPost().size();
		if (post != null) post.getMutedPostsByPost().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkMutedPostsByPost(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkMutedPostsByPost(this);
		if (value != null) value.linkMutedPostsByPost(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	/** Creates a MutedPost without hydrating inverse collections. */
	public static MutedPost create(User user, Post post) {
		MutedPost entity = new MutedPost();
		entity.user = Objects.requireNonNull(user, "Quan hệ user không được trống");
		entity.post = Objects.requireNonNull(post, "Quan hệ post không được trống");
		return entity;
	}
}
