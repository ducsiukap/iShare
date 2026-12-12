package vn.ishare.ai.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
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
@Table(name = "post_summaries")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostSummary {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "content", nullable = false, columnDefinition = "text")
	private String content;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz")
	private Instant createdAt;

	@Column(name = "source_text_version")
	private @Nullable Long sourceTextVersion;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "post_id", nullable = false, unique = true)
	private @Nullable Post post;

	public PostSummary(
		String content,
		Instant createdAt,
		Post post) {
		this(content, createdAt, post, post.getTextVersion());
	}

	public PostSummary(
		String content,
		Instant createdAt,
		Post post,
		long sourceTextVersion) {
		Objects.requireNonNull(content, "Trường content không được trống");
		Objects.requireNonNull(createdAt, "Trường createdAt không được trống");
		validatePost(post);
		this.content = content;
		this.createdAt = createdAt;
		this.sourceTextVersion = sourceTextVersion;
		changePost(post);
	}

	public void refresh(String content, Instant createdAt, long sourceTextVersion) {
		Objects.requireNonNull(content, "Trường content không được trống");
		Objects.requireNonNull(createdAt, "Trường createdAt không được trống");
		this.content = content;
		this.createdAt = createdAt;
		this.sourceTextVersion = sourceTextVersion;
	}

	private void validatePost(@Nullable Post value) {
		Objects.requireNonNull(value, "Quan hệ post không được trống");
		if (value != null && value.getSummary() != null && !sameRow(value.getSummary(), this, PostSummary::getId))
		throw new IllegalStateException("Quan hệ summary đã có đối tượng khác");
		if (post != null) post.getSummary();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkSummary(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkSummary(this);
		if (value != null) value.linkSummary(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
