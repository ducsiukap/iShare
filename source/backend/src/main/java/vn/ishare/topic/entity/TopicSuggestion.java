package vn.ishare.topic.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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
import vn.ishare.post.entity.Post;
import vn.ishare.topic.entity.SuggestedTopic;
import vn.ishare.topic.entity.TopicSuggestionFeedback;
import vn.ishare.topic.enums.TopicSuggestionStatus;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "topic_suggestions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TopicSuggestion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private TopicSuggestionStatus status;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz")
	private Instant createdAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "post_id", nullable = false)
	private @Nullable Post post;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "author_id", nullable = true)
	private @Nullable User author;

	@OneToMany(mappedBy = "topicSuggestion", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<SuggestedTopic> suggestedTopics = new ArrayList<>();

	@OneToOne(mappedBy = "topicSuggestion", fetch = FetchType.LAZY)
	private @Nullable TopicSuggestionFeedback topicSuggestionFeedbackByTopicSuggestion;

	public TopicSuggestion(
		TopicSuggestionStatus status,
		Instant createdAt,
		Post post,
		@Nullable User author) {
		Objects.requireNonNull(status, "Trường status không được trống");
		Objects.requireNonNull(createdAt, "Trường createdAt không được trống");
		validatePost(post);
		validateAuthor(author);
		this.status = status;
		this.createdAt = createdAt;
		changePost(post);
		changeAuthor(author);
	}

	private void validatePost(@Nullable Post value) {
		Objects.requireNonNull(value, "Quan hệ post không được trống");
		if (value != null) value.getTopicSuggestionsByPost().size();
		if (post != null) post.getTopicSuggestionsByPost().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkTopicSuggestionsByPost(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkTopicSuggestionsByPost(this);
		if (value != null) value.linkTopicSuggestionsByPost(this);
	}

	private void validateAuthor(@Nullable User value) {
		if (value != null) value.getTopicSuggestionsByAuthor().size();
		if (author != null) author.getTopicSuggestionsByAuthor().size();
	}

	public boolean referencesAuthor(@Nullable User value) {
		return sameRow(author, value, User::getId);
	}

	public void changeAuthor(@Nullable User value) {
		validateAuthor(value);
		if (sameRow(author, value, User::getId)) {
			if (value != null) value.linkTopicSuggestionsByAuthor(this);
			return;
		}
		User previous = author;
		author = value;
		if (previous != null) previous.unlinkTopicSuggestionsByAuthor(this);
		if (value != null) value.linkTopicSuggestionsByAuthor(this);
	}

	public List<SuggestedTopic> getSuggestedTopics() {
		return Collections.unmodifiableList(suggestedTopics);
	}

	public void addToSuggestedTopics(SuggestedTopic value) {
		Objects.requireNonNull(value).changeTopicSuggestion(this);
	}

	public void removeFromSuggestedTopics(SuggestedTopic value) {
		Objects.requireNonNull(value);
		if (value.referencesTopicSuggestion(this)) value.changeTopicSuggestion(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkSuggestedTopics(SuggestedTopic value) {
		Objects.requireNonNull(value);
		if (!value.referencesTopicSuggestion(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (suggestedTopics.stream().noneMatch(item -> sameRow(item, value, SuggestedTopic::getId))) suggestedTopics.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkSuggestedTopics(SuggestedTopic value) {
		Objects.requireNonNull(value);
		if (value.referencesTopicSuggestion(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (suggestedTopics.stream().anyMatch(item -> sameRow(item, value, SuggestedTopic::getId) && item.referencesTopicSuggestion(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		suggestedTopics.removeIf(item -> sameRow(item, value, SuggestedTopic::getId));
	}

	public void changeTopicSuggestionFeedbackByTopicSuggestion(@Nullable TopicSuggestionFeedback value) {
		if (value != null) {
			value.changeTopicSuggestion(this);
		} else if (topicSuggestionFeedbackByTopicSuggestion != null) {
			topicSuggestionFeedbackByTopicSuggestion.changeTopicSuggestion(null);
		}
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkTopicSuggestionFeedbackByTopicSuggestion(TopicSuggestionFeedback value) {
		Objects.requireNonNull(value);
		if (!value.referencesTopicSuggestion(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (topicSuggestionFeedbackByTopicSuggestion != null && !sameRow(topicSuggestionFeedbackByTopicSuggestion, value, TopicSuggestionFeedback::getId))
			throw new IllegalStateException("Quan hệ topicSuggestionFeedbackByTopicSuggestion đã có đối tượng khác");
		topicSuggestionFeedbackByTopicSuggestion = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkTopicSuggestionFeedbackByTopicSuggestion(TopicSuggestionFeedback value) {
		Objects.requireNonNull(value);
		if (value.referencesTopicSuggestion(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (topicSuggestionFeedbackByTopicSuggestion != null && sameRow(topicSuggestionFeedbackByTopicSuggestion, value, TopicSuggestionFeedback::getId) && topicSuggestionFeedbackByTopicSuggestion.referencesTopicSuggestion(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(topicSuggestionFeedbackByTopicSuggestion, value, TopicSuggestionFeedback::getId)) topicSuggestionFeedbackByTopicSuggestion = null;
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
