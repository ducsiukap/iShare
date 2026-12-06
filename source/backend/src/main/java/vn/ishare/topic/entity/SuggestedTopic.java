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
import vn.ishare.topic.entity.TopicSuggestion;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "suggested_topics")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SuggestedTopic {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "topic_suggestion_id", nullable = false)
	private @Nullable TopicSuggestion topicSuggestion;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "topic_id", nullable = false)
	private @Nullable Topic topic;

	public SuggestedTopic(
		TopicSuggestion topicSuggestion,
		Topic topic) {
		validateTopicSuggestion(topicSuggestion);
		validateTopic(topic);
		changeTopicSuggestion(topicSuggestion);
		changeTopic(topic);
	}

	private void validateTopicSuggestion(@Nullable TopicSuggestion value) {
		Objects.requireNonNull(value, "Quan hệ topicSuggestion không được trống");
		if (value != null) value.getSuggestedTopics().size();
		if (topicSuggestion != null) topicSuggestion.getSuggestedTopics().size();
	}

	public boolean referencesTopicSuggestion(@Nullable TopicSuggestion value) {
		return sameRow(topicSuggestion, value, TopicSuggestion::getId);
	}

	public void changeTopicSuggestion(@Nullable TopicSuggestion value) {
		validateTopicSuggestion(value);
		if (sameRow(topicSuggestion, value, TopicSuggestion::getId)) {
			if (value != null) value.linkSuggestedTopics(this);
			return;
		}
		TopicSuggestion previous = topicSuggestion;
		topicSuggestion = value;
		if (previous != null) previous.unlinkSuggestedTopics(this);
		if (value != null) value.linkSuggestedTopics(this);
	}

	private void validateTopic(@Nullable Topic value) {
		Objects.requireNonNull(value, "Quan hệ topic không được trống");
		if (value != null) value.getSuggestedTopicsByTopic().size();
		if (topic != null) topic.getSuggestedTopicsByTopic().size();
	}

	public boolean referencesTopic(@Nullable Topic value) {
		return sameRow(topic, value, Topic::getId);
	}

	public void changeTopic(@Nullable Topic value) {
		validateTopic(value);
		if (sameRow(topic, value, Topic::getId)) {
			if (value != null) value.linkSuggestedTopicsByTopic(this);
			return;
		}
		Topic previous = topic;
		topic = value;
		if (previous != null) previous.unlinkSuggestedTopicsByTopic(this);
		if (value != null) value.linkSuggestedTopicsByTopic(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
