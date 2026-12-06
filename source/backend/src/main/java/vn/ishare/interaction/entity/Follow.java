package vn.ishare.interaction.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.topic.entity.Topic;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "follows")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Follow {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "followed_at", nullable = false, columnDefinition = "timestamptz")
	private Instant followedAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "follower_id", nullable = false)
	private @Nullable User follower;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "followed_user_id", nullable = true)
	private @Nullable User followedUser;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "topic_id", nullable = true)
	private @Nullable Topic topic;

	public Follow(
		Instant followedAt,
		User follower,
		@Nullable User followedUser,
		@Nullable Topic topic) {
		Objects.requireNonNull(followedAt, "Trường followedAt không được trống");
		validateFollower(follower);
		validateFollowedUser(followedUser);
		validateTopic(topic);
		this.followedAt = followedAt;
		changeFollower(follower);
		changeFollowedUser(followedUser);
		changeTopic(topic);
	}

	private void validateFollower(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ follower không được trống");
		if (value != null) value.getFollowsByFollower().size();
		if (follower != null) follower.getFollowsByFollower().size();
	}

	public boolean referencesFollower(@Nullable User value) {
		return sameRow(follower, value, User::getId);
	}

	public void changeFollower(@Nullable User value) {
		validateFollower(value);
		if (sameRow(follower, value, User::getId)) {
			if (value != null) value.linkFollowsByFollower(this);
			return;
		}
		User previous = follower;
		follower = value;
		if (previous != null) previous.unlinkFollowsByFollower(this);
		if (value != null) value.linkFollowsByFollower(this);
	}

	private void validateFollowedUser(@Nullable User value) {
		if (value != null) value.getFollowsByFollowedUser().size();
		if (followedUser != null) followedUser.getFollowsByFollowedUser().size();
	}

	public boolean referencesFollowedUser(@Nullable User value) {
		return sameRow(followedUser, value, User::getId);
	}

	public void changeFollowedUser(@Nullable User value) {
		validateFollowedUser(value);
		if (sameRow(followedUser, value, User::getId)) {
			if (value != null) value.linkFollowsByFollowedUser(this);
			return;
		}
		User previous = followedUser;
		followedUser = value;
		if (previous != null) previous.unlinkFollowsByFollowedUser(this);
		if (value != null) value.linkFollowsByFollowedUser(this);
	}

	private void validateTopic(@Nullable Topic value) {
		if (value != null) value.getFollowsByTopic().size();
		if (topic != null) topic.getFollowsByTopic().size();
	}

	public boolean referencesTopic(@Nullable Topic value) {
		return sameRow(topic, value, Topic::getId);
	}

	public void changeTopic(@Nullable Topic value) {
		validateTopic(value);
		if (sameRow(topic, value, Topic::getId)) {
			if (value != null) value.linkFollowsByTopic(this);
			return;
		}
		Topic previous = topic;
		topic = value;
		if (previous != null) previous.unlinkFollowsByTopic(this);
		if (value != null) value.linkFollowsByTopic(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
