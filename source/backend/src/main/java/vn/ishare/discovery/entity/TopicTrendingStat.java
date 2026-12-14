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
import vn.ishare.topic.entity.Topic;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "topic_trending_stats", indexes = {
	@Index(name = "ix_topic_trending_rank", columnList = "score DESC, topic_id DESC")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TopicTrendingStat {

	@Column(name = "score", nullable = false)
	private int score;

	@Column(name = "new_post_count", nullable = false)
	private int newPostCount;

	@Column(name = "computed_at", nullable = false, columnDefinition = "timestamptz")
	private Instant computedAt;

	@Id
	@Column(name = "topic_id", nullable = false)
	private @Nullable Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId
	@JoinColumn(name = "topic_id", nullable = false, unique = true)
	private @Nullable Topic topic;

	public TopicTrendingStat(
		int score,
		int newPostCount,
		Instant computedAt,
		Topic topic) {
		Objects.requireNonNull(computedAt, "Trường computedAt không được trống");
		validateTopic(topic);
		this.score = score;
		this.newPostCount = newPostCount;
		this.computedAt = computedAt;
		changeTopic(topic);
	}

	/** Owns only the FK; deliberately avoids inverse linkers and lazy owner hydration. */
	public static TopicTrendingStat create(Topic ref, int score, int newPostCount, Instant computedAt) {
		Objects.requireNonNull(ref);
		Objects.requireNonNull(computedAt);
		if (score < 0 || newPostCount < 0) throw new IllegalArgumentException("Invalid trending score");
		var stat = new TopicTrendingStat();
		stat.topic = ref;
		stat.score = score;
		stat.newPostCount = newPostCount;
		stat.computedAt = computedAt;
		return stat;
	}

	private void validateTopic(@Nullable Topic value) {
		Objects.requireNonNull(value, "Quan hệ topic không được trống");
		if (id != null && (value == null || !id.equals(value.getId()))) throw new IllegalStateException("Không được đổi quan hệ dùng chung khóa chính");
		if (value != null && value.getTopicTrendingStatByTopic() != null && !sameRow(value.getTopicTrendingStatByTopic(), this, TopicTrendingStat::getId))
		throw new IllegalStateException("Quan hệ topicTrendingStatByTopic đã có đối tượng khác");
		if (topic != null) topic.getTopicTrendingStatByTopic();
	}

	public boolean referencesTopic(@Nullable Topic value) {
		return sameRow(topic, value, Topic::getId);
	}

	public void changeTopic(@Nullable Topic value) {
		validateTopic(value);
		if (sameRow(topic, value, Topic::getId)) {
			if (value != null) value.linkTopicTrendingStatByTopic(this);
			return;
		}
		Topic previous = topic;
		topic = value;
		if (previous != null) previous.unlinkTopicTrendingStatByTopic(this);
		if (value != null) value.linkTopicTrendingStatByTopic(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
