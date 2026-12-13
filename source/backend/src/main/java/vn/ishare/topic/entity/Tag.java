package vn.ishare.topic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.discovery.entity.TagTrendingStat;
import vn.ishare.topic.entity.PostTag;
import vn.ishare.topic.enums.TagStatus;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "tags")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Tag {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "name", nullable = false, unique = true, length = 30)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private TagStatus status;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz")
	private Instant createdAt;

	@OneToMany(mappedBy = "tag", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<PostTag> postTagsByTag = new ArrayList<>();

	@OneToOne(mappedBy = "tag", fetch = FetchType.LAZY)
	private @Nullable TagTrendingStat tagTrendingStatByTag;

	public Tag(
		String name,
		TagStatus status,
		Instant createdAt) {
		Objects.requireNonNull(name, "Trường name không được trống");
		Objects.requireNonNull(status, "Trường status không được trống");
		Objects.requireNonNull(createdAt, "Trường createdAt không được trống");
		this.name = name;
		this.status = status;
		this.createdAt = createdAt;
	}

	/**
	 * Transitions the tag to {@code targetStatus} without altering its name or post links (BR-M05-25).
	 *
	 * @return {@code true} if the status actually changed; {@code false} when already at {@code targetStatus}.
	 */
	public boolean changeStatus(TagStatus targetStatus) {
		Objects.requireNonNull(targetStatus, "Trường status không được trống");
		if (this.status == targetStatus) {
			return false;
		}
		this.status = targetStatus;
		return true;
	}

	public List<PostTag> getPostTagsByTag() {
		return Collections.unmodifiableList(postTagsByTag);
	}

	public void addToPostTagsByTag(PostTag value) {
		Objects.requireNonNull(value).changeTag(this);
	}

	public void removeFromPostTagsByTag(PostTag value) {
		Objects.requireNonNull(value);
		if (value.referencesTag(this)) value.changeTag(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkPostTagsByTag(PostTag value) {
		Objects.requireNonNull(value);
		if (!value.referencesTag(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postTagsByTag.stream().noneMatch(item -> sameRow(item, value, PostTag::getId))) postTagsByTag.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkPostTagsByTag(PostTag value) {
		Objects.requireNonNull(value);
		if (value.referencesTag(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postTagsByTag.stream().anyMatch(item -> sameRow(item, value, PostTag::getId) && item.referencesTag(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		postTagsByTag.removeIf(item -> sameRow(item, value, PostTag::getId));
	}

	public void changeTagTrendingStatByTag(@Nullable TagTrendingStat value) {
		if (value != null) {
			value.changeTag(this);
		} else if (tagTrendingStatByTag != null) {
			tagTrendingStatByTag.changeTag(null);
		}
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkTagTrendingStatByTag(TagTrendingStat value) {
		Objects.requireNonNull(value);
		if (!value.referencesTag(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (tagTrendingStatByTag != null && !sameRow(tagTrendingStatByTag, value, TagTrendingStat::getId))
			throw new IllegalStateException("Quan hệ tagTrendingStatByTag đã có đối tượng khác");
		tagTrendingStatByTag = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkTagTrendingStatByTag(TagTrendingStat value) {
		Objects.requireNonNull(value);
		if (value.referencesTag(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (tagTrendingStatByTag != null && sameRow(tagTrendingStatByTag, value, TagTrendingStat::getId) && tagTrendingStatByTag.referencesTag(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(tagTrendingStatByTag, value, TagTrendingStat::getId)) tagTrendingStatByTag = null;
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
