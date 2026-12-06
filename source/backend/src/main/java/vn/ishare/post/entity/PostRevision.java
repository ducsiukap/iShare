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
import vn.ishare.post.entity.Post;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "post_revisions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostRevision {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "content", nullable = false, columnDefinition = "text")
	private String content;

	@Column(name = "title", nullable = false, columnDefinition = "text")
	private String title;

	@Column(name = "edited_at", nullable = false, columnDefinition = "timestamptz")
	private Instant editedAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "post_id", nullable = false)
	private @Nullable Post post;

	public PostRevision(
		String content,
		String title,
		Instant editedAt,
		Post post) {
		Objects.requireNonNull(content, "Trường content không được trống");
		Objects.requireNonNull(title, "Trường title không được trống");
		Objects.requireNonNull(editedAt, "Trường editedAt không được trống");
		validatePost(post);
		this.content = content;
		this.title = title;
		this.editedAt = editedAt;
		changePost(post);
	}

	private void validatePost(@Nullable Post value) {
		Objects.requireNonNull(value, "Quan hệ post không được trống");
		if (value != null) value.getRevisions().size();
		if (post != null) post.getRevisions().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkRevisions(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkRevisions(this);
		if (value != null) value.linkRevisions(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
