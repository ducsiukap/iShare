package vn.ishare.post.entity;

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
import vn.ishare.post.entity.PollOption;
import vn.ishare.post.entity.Post;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "polls")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Poll {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "allow_multiple", nullable = false)
	private boolean allowMultiple;

	@Column(name = "show_result_before_vote", nullable = false)
	private boolean showResultBeforeVote;

	@Column(name = "expires_at", nullable = false, columnDefinition = "timestamptz")
	private Instant expiresAt;

	@Column(name = "is_closed", nullable = false)
	private boolean isClosed;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "post_id", nullable = false, unique = true)
	private @Nullable Post post;

	@OneToMany(mappedBy = "poll", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<PollOption> options = new ArrayList<>();

	public Poll(
		boolean allowMultiple,
		boolean showResultBeforeVote,
		Instant expiresAt,
		boolean isClosed,
		Post post) {
		Objects.requireNonNull(expiresAt, "Trường expiresAt không được trống");
		validatePost(post);
		this.allowMultiple = allowMultiple;
		this.showResultBeforeVote = showResultBeforeVote;
		this.expiresAt = expiresAt;
		this.isClosed = isClosed;
		changePost(post);
	}

	private void validatePost(@Nullable Post value) {
		Objects.requireNonNull(value, "Quan hệ post không được trống");
		if (value != null && value.getPoll() != null && !sameRow(value.getPoll(), this, Poll::getId))
		throw new IllegalStateException("Quan hệ poll đã có đối tượng khác");
		if (post != null) post.getPoll();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkPoll(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkPoll(this);
		if (value != null) value.linkPoll(this);
	}

	public List<PollOption> getOptions() {
		return Collections.unmodifiableList(options);
	}

	public void addToOptions(PollOption value) {
		Objects.requireNonNull(value).changePoll(this);
	}

	public void removeFromOptions(PollOption value) {
		Objects.requireNonNull(value);
		if (value.referencesPoll(this)) value.changePoll(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkOptions(PollOption value) {
		Objects.requireNonNull(value);
		if (!value.referencesPoll(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (options.stream().noneMatch(item -> sameRow(item, value, PollOption::getId))) options.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkOptions(PollOption value) {
		Objects.requireNonNull(value);
		if (value.referencesPoll(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (options.stream().anyMatch(item -> sameRow(item, value, PollOption::getId) && item.referencesPoll(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		options.removeIf(item -> sameRow(item, value, PollOption::getId));
	}

	public boolean isEffectivelyClosed(Instant now) {
		return isClosed || !now.isBefore(expiresAt);
	}

	/** Updates deadline; returns true if this transition closed the poll immediately (newDeadline == now). */
	public boolean changeDeadline(Instant newDeadline, Instant now) {
		Objects.requireNonNull(newDeadline);
		this.expiresAt = newDeadline;
		if (!newDeadline.isAfter(now)) {
			boolean becameClosed = !this.isClosed;
			this.isClosed = true;
			return becameClosed;
		}
		return false;
	}

	public boolean endNow(Instant now) {
		boolean becameClosed = !this.isClosed;
		this.expiresAt = now;
		this.isClosed = true;
		return becameClosed;
	}

	public boolean closeIfDue(Instant now) {
		if (!this.isClosed && !now.isBefore(this.expiresAt)) {
			this.isClosed = true;
			return true;
		}
		return false;
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
