package vn.ishare.topic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import vn.ishare.discovery.entity.TopicTrendingStat;
import vn.ishare.interaction.entity.Follow;
import vn.ishare.topic.entity.ChosenTopic;
import vn.ishare.topic.entity.PostTopic;
import vn.ishare.topic.entity.SuggestedTopic;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "topics")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Topic {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "name", nullable = false, unique = true, columnDefinition = "text")
	private String name;

	@Column(name = "deleted_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant deletedAt;

	@OneToMany(mappedBy = "topic", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<PostTopic> postTopicsByTopic = new ArrayList<>();

	@OneToMany(mappedBy = "topic", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<SuggestedTopic> suggestedTopicsByTopic = new ArrayList<>();

	@OneToMany(mappedBy = "topic", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ChosenTopic> chosenTopicsByTopic = new ArrayList<>();

	@OneToMany(mappedBy = "topic", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Follow> followsByTopic = new ArrayList<>();

	@OneToOne(mappedBy = "topic", fetch = FetchType.LAZY)
	private @Nullable TopicTrendingStat topicTrendingStatByTopic;

	public Topic(
		String name,
		@Nullable Instant deletedAt) {
		Objects.requireNonNull(name, "Trường name không được trống");
		this.name = name;
		this.deletedAt = deletedAt;
	}

	public List<PostTopic> getPostTopicsByTopic() {
		return Collections.unmodifiableList(postTopicsByTopic);
	}

	public void addToPostTopicsByTopic(PostTopic value) {
		Objects.requireNonNull(value).changeTopic(this);
	}

	public void removeFromPostTopicsByTopic(PostTopic value) {
		Objects.requireNonNull(value);
		if (value.referencesTopic(this)) value.changeTopic(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkPostTopicsByTopic(PostTopic value) {
		Objects.requireNonNull(value);
		if (!value.referencesTopic(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postTopicsByTopic.stream().noneMatch(item -> sameRow(item, value, PostTopic::getId))) postTopicsByTopic.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkPostTopicsByTopic(PostTopic value) {
		Objects.requireNonNull(value);
		if (value.referencesTopic(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postTopicsByTopic.stream().anyMatch(item -> sameRow(item, value, PostTopic::getId) && item.referencesTopic(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		postTopicsByTopic.removeIf(item -> sameRow(item, value, PostTopic::getId));
	}

	public List<SuggestedTopic> getSuggestedTopicsByTopic() {
		return Collections.unmodifiableList(suggestedTopicsByTopic);
	}

	public void addToSuggestedTopicsByTopic(SuggestedTopic value) {
		Objects.requireNonNull(value).changeTopic(this);
	}

	public void removeFromSuggestedTopicsByTopic(SuggestedTopic value) {
		Objects.requireNonNull(value);
		if (value.referencesTopic(this)) value.changeTopic(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkSuggestedTopicsByTopic(SuggestedTopic value) {
		Objects.requireNonNull(value);
		if (!value.referencesTopic(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (suggestedTopicsByTopic.stream().noneMatch(item -> sameRow(item, value, SuggestedTopic::getId))) suggestedTopicsByTopic.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkSuggestedTopicsByTopic(SuggestedTopic value) {
		Objects.requireNonNull(value);
		if (value.referencesTopic(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (suggestedTopicsByTopic.stream().anyMatch(item -> sameRow(item, value, SuggestedTopic::getId) && item.referencesTopic(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		suggestedTopicsByTopic.removeIf(item -> sameRow(item, value, SuggestedTopic::getId));
	}

	public List<ChosenTopic> getChosenTopicsByTopic() {
		return Collections.unmodifiableList(chosenTopicsByTopic);
	}

	public void addToChosenTopicsByTopic(ChosenTopic value) {
		Objects.requireNonNull(value).changeTopic(this);
	}

	public void removeFromChosenTopicsByTopic(ChosenTopic value) {
		Objects.requireNonNull(value);
		if (value.referencesTopic(this)) value.changeTopic(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkChosenTopicsByTopic(ChosenTopic value) {
		Objects.requireNonNull(value);
		if (!value.referencesTopic(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (chosenTopicsByTopic.stream().noneMatch(item -> sameRow(item, value, ChosenTopic::getId))) chosenTopicsByTopic.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkChosenTopicsByTopic(ChosenTopic value) {
		Objects.requireNonNull(value);
		if (value.referencesTopic(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (chosenTopicsByTopic.stream().anyMatch(item -> sameRow(item, value, ChosenTopic::getId) && item.referencesTopic(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		chosenTopicsByTopic.removeIf(item -> sameRow(item, value, ChosenTopic::getId));
	}

	public List<Follow> getFollowsByTopic() {
		return Collections.unmodifiableList(followsByTopic);
	}

	public void addToFollowsByTopic(Follow value) {
		Objects.requireNonNull(value).changeTopic(this);
	}

	public void removeFromFollowsByTopic(Follow value) {
		Objects.requireNonNull(value);
		if (value.referencesTopic(this)) value.changeTopic(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkFollowsByTopic(Follow value) {
		Objects.requireNonNull(value);
		if (!value.referencesTopic(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (followsByTopic.stream().noneMatch(item -> sameRow(item, value, Follow::getId))) followsByTopic.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkFollowsByTopic(Follow value) {
		Objects.requireNonNull(value);
		if (value.referencesTopic(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (followsByTopic.stream().anyMatch(item -> sameRow(item, value, Follow::getId) && item.referencesTopic(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		followsByTopic.removeIf(item -> sameRow(item, value, Follow::getId));
	}

	public void changeTopicTrendingStatByTopic(@Nullable TopicTrendingStat value) {
		if (value != null) {
			value.changeTopic(this);
		} else if (topicTrendingStatByTopic != null) {
			topicTrendingStatByTopic.changeTopic(null);
		}
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkTopicTrendingStatByTopic(TopicTrendingStat value) {
		Objects.requireNonNull(value);
		if (!value.referencesTopic(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (topicTrendingStatByTopic != null && !sameRow(topicTrendingStatByTopic, value, TopicTrendingStat::getId))
			throw new IllegalStateException("Quan hệ topicTrendingStatByTopic đã có đối tượng khác");
		topicTrendingStatByTopic = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkTopicTrendingStatByTopic(TopicTrendingStat value) {
		Objects.requireNonNull(value);
		if (value.referencesTopic(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (topicTrendingStatByTopic != null && sameRow(topicTrendingStatByTopic, value, TopicTrendingStat::getId) && topicTrendingStatByTopic.referencesTopic(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(topicTrendingStatByTopic, value, TopicTrendingStat::getId)) topicTrendingStatByTopic = null;
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
