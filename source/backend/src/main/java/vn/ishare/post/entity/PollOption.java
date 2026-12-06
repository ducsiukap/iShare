package vn.ishare.post.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.entity.Poll;
import vn.ishare.post.entity.PollSelection;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "poll_options")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PollOption {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "label", nullable = false, columnDefinition = "text")
	private String label;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "poll_id", nullable = false)
	private @Nullable Poll poll;

	@OneToMany(mappedBy = "pollOption", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<PollSelection> selections = new ArrayList<>();

	public PollOption(
		String label,
		Poll poll) {
		Objects.requireNonNull(label, "Trường label không được trống");
		validatePoll(poll);
		this.label = label;
		changePoll(poll);
	}

	private void validatePoll(@Nullable Poll value) {
		Objects.requireNonNull(value, "Quan hệ poll không được trống");
		if (value != null) value.getOptions().size();
		if (poll != null) poll.getOptions().size();
	}

	public boolean referencesPoll(@Nullable Poll value) {
		return sameRow(poll, value, Poll::getId);
	}

	public void changePoll(@Nullable Poll value) {
		validatePoll(value);
		if (sameRow(poll, value, Poll::getId)) {
			if (value != null) value.linkOptions(this);
			return;
		}
		Poll previous = poll;
		poll = value;
		if (previous != null) previous.unlinkOptions(this);
		if (value != null) value.linkOptions(this);
	}

	public List<PollSelection> getSelections() {
		return Collections.unmodifiableList(selections);
	}

	public void addToSelections(PollSelection value) {
		Objects.requireNonNull(value).changePollOption(this);
	}

	public void removeFromSelections(PollSelection value) {
		Objects.requireNonNull(value);
		if (value.referencesPollOption(this)) value.changePollOption(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkSelections(PollSelection value) {
		Objects.requireNonNull(value);
		if (!value.referencesPollOption(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (selections.stream().noneMatch(item -> sameRow(item, value, PollSelection::getId))) selections.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkSelections(PollSelection value) {
		Objects.requireNonNull(value);
		if (value.referencesPollOption(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (selections.stream().anyMatch(item -> sameRow(item, value, PollSelection::getId) && item.referencesPollOption(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		selections.removeIf(item -> sameRow(item, value, PollSelection::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
