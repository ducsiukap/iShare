package vn.ishare.topic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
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
import vn.ishare.topic.entity.ChosenTopic;
import vn.ishare.topic.entity.TopicSuggestion;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "topic_suggestion_feedbacks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TopicSuggestionFeedback {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "recorded_at", nullable = false, columnDefinition = "timestamptz")
	private Instant recordedAt;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "topic_suggestion_id", nullable = false, unique = true)
	private @Nullable TopicSuggestion topicSuggestion;

	@OneToMany(mappedBy = "topicSuggestionFeedback", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ChosenTopic> chosenTopics = new ArrayList<>();

	public TopicSuggestionFeedback(
		Instant recordedAt,
		TopicSuggestion topicSuggestion) {
		Objects.requireNonNull(recordedAt, "Trường recordedAt không được trống");
		validateTopicSuggestion(topicSuggestion);
		this.recordedAt = recordedAt;
		changeTopicSuggestion(topicSuggestion);
	}

	private void validateTopicSuggestion(@Nullable TopicSuggestion value) {
		Objects.requireNonNull(value, "Quan hệ topicSuggestion không được trống");
		if (value != null && value.getTopicSuggestionFeedbackByTopicSuggestion() != null && !sameRow(value.getTopicSuggestionFeedbackByTopicSuggestion(), this, TopicSuggestionFeedback::getId))
		throw new IllegalStateException("Quan hệ topicSuggestionFeedbackByTopicSuggestion đã có đối tượng khác");
		if (topicSuggestion != null) topicSuggestion.getTopicSuggestionFeedbackByTopicSuggestion();
	}

	public boolean referencesTopicSuggestion(@Nullable TopicSuggestion value) {
		return sameRow(topicSuggestion, value, TopicSuggestion::getId);
	}

	public void changeTopicSuggestion(@Nullable TopicSuggestion value) {
		validateTopicSuggestion(value);
		if (sameRow(topicSuggestion, value, TopicSuggestion::getId)) {
			if (value != null) value.linkTopicSuggestionFeedbackByTopicSuggestion(this);
			return;
		}
		TopicSuggestion previous = topicSuggestion;
		topicSuggestion = value;
		if (previous != null) previous.unlinkTopicSuggestionFeedbackByTopicSuggestion(this);
		if (value != null) value.linkTopicSuggestionFeedbackByTopicSuggestion(this);
	}

	public List<ChosenTopic> getChosenTopics() {
		return Collections.unmodifiableList(chosenTopics);
	}

	public void addToChosenTopics(ChosenTopic value) {
		Objects.requireNonNull(value).changeTopicSuggestionFeedback(this);
	}

	public void removeFromChosenTopics(ChosenTopic value) {
		Objects.requireNonNull(value);
		if (value.referencesTopicSuggestionFeedback(this)) value.changeTopicSuggestionFeedback(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkChosenTopics(ChosenTopic value) {
		Objects.requireNonNull(value);
		if (!value.referencesTopicSuggestionFeedback(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (chosenTopics.stream().noneMatch(item -> sameRow(item, value, ChosenTopic::getId))) chosenTopics.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkChosenTopics(ChosenTopic value) {
		Objects.requireNonNull(value);
		if (value.referencesTopicSuggestionFeedback(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (chosenTopics.stream().anyMatch(item -> sameRow(item, value, ChosenTopic::getId) && item.referencesTopicSuggestionFeedback(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		chosenTopics.removeIf(item -> sameRow(item, value, ChosenTopic::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
