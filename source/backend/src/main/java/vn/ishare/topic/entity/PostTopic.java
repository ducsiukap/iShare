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
import vn.ishare.topic.entity.Topic;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "post_topics")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostTopic {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "topic_id", nullable = false)
	private @Nullable Topic topic;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "post_id", nullable = false)
	private @Nullable Post post;

	public PostTopic(
		Topic topic,
		Post post) {
		validateTopic(topic);
		validatePost(post);
		changeTopic(topic);
		changePost(post);
	}

	private void validateTopic(@Nullable Topic value) {
		Objects.requireNonNull(value, "Quan hệ topic không được trống");
		if (value != null) value.getPostTopicsByTopic().size();
		if (topic != null) topic.getPostTopicsByTopic().size();
	}

	public boolean referencesTopic(@Nullable Topic value) {
		return sameRow(topic, value, Topic::getId);
	}

	public void changeTopic(@Nullable Topic value) {
		validateTopic(value);
		if (sameRow(topic, value, Topic::getId)) {
			if (value != null) value.linkPostTopicsByTopic(this);
			return;
		}
		Topic previous = topic;
		topic = value;
		if (previous != null) previous.unlinkPostTopicsByTopic(this);
		if (value != null) value.linkPostTopicsByTopic(this);
	}

	private void validatePost(@Nullable Post value) {
		Objects.requireNonNull(value, "Quan hệ post không được trống");
		if (value != null) value.getPostTopics().size();
		if (post != null) post.getPostTopics().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkPostTopics(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkPostTopics(this);
		if (value != null) value.linkPostTopics(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
