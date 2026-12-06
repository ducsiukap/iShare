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
import vn.ishare.topic.entity.Topic;
import vn.ishare.topic.entity.TopicSuggestionFeedback;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "chosen_topics")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChosenTopic {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "topic_suggestion_feedback_id", nullable = false)
	private @Nullable TopicSuggestionFeedback topicSuggestionFeedback;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "topic_id", nullable = false)
	private @Nullable Topic topic;

	public ChosenTopic(
		TopicSuggestionFeedback topicSuggestionFeedback,
		Topic topic) {
		validateTopicSuggestionFeedback(topicSuggestionFeedback);
		validateTopic(topic);
		changeTopicSuggestionFeedback(topicSuggestionFeedback);
		changeTopic(topic);
	}

	private void validateTopicSuggestionFeedback(@Nullable TopicSuggestionFeedback value) {
		Objects.requireNonNull(value, "Quan hệ topicSuggestionFeedback không được trống");
		if (value != null) value.getChosenTopics().size();
		if (topicSuggestionFeedback != null) topicSuggestionFeedback.getChosenTopics().size();
	}

	public boolean referencesTopicSuggestionFeedback(@Nullable TopicSuggestionFeedback value) {
		return sameRow(topicSuggestionFeedback, value, TopicSuggestionFeedback::getId);
	}

	public void changeTopicSuggestionFeedback(@Nullable TopicSuggestionFeedback value) {
		validateTopicSuggestionFeedback(value);
		if (sameRow(topicSuggestionFeedback, value, TopicSuggestionFeedback::getId)) {
			if (value != null) value.linkChosenTopics(this);
			return;
		}
		TopicSuggestionFeedback previous = topicSuggestionFeedback;
		topicSuggestionFeedback = value;
		if (previous != null) previous.unlinkChosenTopics(this);
		if (value != null) value.linkChosenTopics(this);
	}

	private void validateTopic(@Nullable Topic value) {
		Objects.requireNonNull(value, "Quan hệ topic không được trống");
		if (value != null) value.getChosenTopicsByTopic().size();
		if (topic != null) topic.getChosenTopicsByTopic().size();
	}

	public boolean referencesTopic(@Nullable Topic value) {
		return sameRow(topic, value, Topic::getId);
	}

	public void changeTopic(@Nullable Topic value) {
		validateTopic(value);
		if (sameRow(topic, value, Topic::getId)) {
			if (value != null) value.linkChosenTopicsByTopic(this);
			return;
		}
		Topic previous = topic;
		topic = value;
		if (previous != null) previous.unlinkChosenTopicsByTopic(this);
		if (value != null) value.linkChosenTopicsByTopic(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
