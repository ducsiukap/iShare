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
import vn.ishare.topic.entity.Tag;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "tag_trending_stats", indexes = {
	@Index(name = "ix_tag_trending_rank", columnList = "score DESC, tag_id DESC")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TagTrendingStat {

	@Column(name = "score", nullable = false)
	private int score;

	@Column(name = "new_post_count", nullable = false)
	private int newPostCount;

	@Column(name = "computed_at", nullable = false, columnDefinition = "timestamptz")
	private Instant computedAt;

	@Id
	@Column(name = "tag_id", nullable = false)
	private @Nullable Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId
	@JoinColumn(name = "tag_id", nullable = false, unique = true)
	private @Nullable Tag tag;

	public TagTrendingStat(
		int score,
		int newPostCount,
		Instant computedAt,
		Tag tag) {
		Objects.requireNonNull(computedAt, "Trường computedAt không được trống");
		validateTag(tag);
		this.score = score;
		this.newPostCount = newPostCount;
		this.computedAt = computedAt;
		changeTag(tag);
	}

	/** Owns only the FK; deliberately avoids inverse linkers and lazy owner hydration. */
	public static TagTrendingStat create(Tag ref, int score, int newPostCount, Instant computedAt) {
		Objects.requireNonNull(ref);
		Objects.requireNonNull(computedAt);
		if (score < 0 || newPostCount < 0) throw new IllegalArgumentException("Invalid trending score");
		var stat = new TagTrendingStat();
		stat.tag = ref;
		stat.score = score;
		stat.newPostCount = newPostCount;
		stat.computedAt = computedAt;
		return stat;
	}

	private void validateTag(@Nullable Tag value) {
		Objects.requireNonNull(value, "Quan hệ tag không được trống");
		if (id != null && (value == null || !id.equals(value.getId()))) throw new IllegalStateException("Không được đổi quan hệ dùng chung khóa chính");
		if (value != null && value.getTagTrendingStatByTag() != null && !sameRow(value.getTagTrendingStatByTag(), this, TagTrendingStat::getId))
		throw new IllegalStateException("Quan hệ tagTrendingStatByTag đã có đối tượng khác");
		if (tag != null) tag.getTagTrendingStatByTag();
	}

	public boolean referencesTag(@Nullable Tag value) {
		return sameRow(tag, value, Tag::getId);
	}

	public void changeTag(@Nullable Tag value) {
		validateTag(value);
		if (sameRow(tag, value, Tag::getId)) {
			if (value != null) value.linkTagTrendingStatByTag(this);
			return;
		}
		Tag previous = tag;
		tag = value;
		if (previous != null) previous.unlinkTagTrendingStatByTag(this);
		if (value != null) value.linkTagTrendingStatByTag(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
