package vn.ishare.discovery.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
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
@Table(name = "post_trending_stats", indexes = {
	@Index(name = "ix_post_trending_rank", columnList = "score DESC, post_id DESC")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostTrendingStat {

	@Column(name = "score", nullable = false)
	private double score;

	@Column(name = "computed_at", nullable = false, columnDefinition = "timestamptz")
	private Instant computedAt;

	@Id
	@Column(name = "post_id", nullable = false)
	private @Nullable Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId
	@JoinColumn(name = "post_id", nullable = false, unique = true)
	private @Nullable Post post;

	public PostTrendingStat(
		double score,
		Instant computedAt,
		Post post) {
		Objects.requireNonNull(computedAt, "Trường computedAt không được trống");
		validatePost(post);
		this.score = score;
		this.computedAt = computedAt;
		changePost(post);
	}

	/** Owns only the FK; deliberately avoids inverse linkers and lazy owner hydration. */
	public static PostTrendingStat create(Post ref, double score, Instant computedAt) {
		Objects.requireNonNull(ref);
		Objects.requireNonNull(computedAt);
		if (score < 0 || !Double.isFinite(score)) throw new IllegalArgumentException("Invalid trending score");
		var stat = new PostTrendingStat();
		stat.post = ref;
		stat.score = score;
		stat.computedAt = computedAt;
		return stat;
	}

	private void validatePost(@Nullable Post value) {
		Objects.requireNonNull(value, "Quan hệ post không được trống");
		if (id != null && (value == null || !id.equals(value.getId()))) throw new IllegalStateException("Không được đổi quan hệ dùng chung khóa chính");
		if (value != null && value.getPostTrendingStatByPost() != null && !sameRow(value.getPostTrendingStatByPost(), this, PostTrendingStat::getId))
		throw new IllegalStateException("Quan hệ postTrendingStatByPost đã có đối tượng khác");
		if (post != null) post.getPostTrendingStatByPost();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkPostTrendingStatByPost(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkPostTrendingStatByPost(this);
		if (value != null) value.linkPostTrendingStatByPost(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
