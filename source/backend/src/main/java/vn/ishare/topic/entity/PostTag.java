package vn.ishare.topic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.entity.Post;
import vn.ishare.topic.entity.Tag;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "post_tags")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostTag {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "tag_id", nullable = false)
	private @Nullable Tag tag;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "post_id", nullable = false)
	private @Nullable Post post;

	public PostTag(
		Tag tag,
		Post post) {
		validateTag(tag);
		validatePost(post);
		changeTag(tag);
		changePost(post);
	}

	private void validateTag(@Nullable Tag value) {
		Objects.requireNonNull(value, "Quan hệ tag không được trống");
		if (value != null) value.getPostTagsByTag().size();
		if (tag != null) tag.getPostTagsByTag().size();
	}

	public boolean referencesTag(@Nullable Tag value) {
		return sameRow(tag, value, Tag::getId);
	}

	public void changeTag(@Nullable Tag value) {
		validateTag(value);
		if (sameRow(tag, value, Tag::getId)) {
			if (value != null) value.linkPostTagsByTag(this);
			return;
		}
		Tag previous = tag;
		tag = value;
		if (previous != null) previous.unlinkPostTagsByTag(this);
		if (value != null) value.linkPostTagsByTag(this);
	}

	private void validatePost(@Nullable Post value) {
		Objects.requireNonNull(value, "Quan hệ post không được trống");
		if (value != null) value.getPostTags().size();
		if (post != null) post.getPostTags().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkPostTags(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkPostTags(this);
		if (value != null) value.linkPostTags(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
