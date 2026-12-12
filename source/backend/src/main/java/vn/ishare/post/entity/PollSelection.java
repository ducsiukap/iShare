package vn.ishare.post.entity;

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
import vn.ishare.post.entity.PollOption;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "poll_selections")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PollSelection {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "poll_option_id", nullable = false)
	private @Nullable PollOption pollOption;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "voter_id", nullable = false)
	private @Nullable User voter;

	public PollSelection(
		PollOption pollOption,
		User voter) {
		validatePollOption(pollOption);
		validateVoter(voter);
		changePollOption(pollOption);
		changeVoter(voter);
	}

	private void validatePollOption(@Nullable PollOption value) {
		Objects.requireNonNull(value, "Quan hệ pollOption không được trống");
		if (value != null) value.getSelections().size();
		if (pollOption != null) pollOption.getSelections().size();
	}

	public boolean referencesPollOption(@Nullable PollOption value) {
		return sameRow(pollOption, value, PollOption::getId);
	}

	public void changePollOption(@Nullable PollOption value) {
		validatePollOption(value);
		if (sameRow(pollOption, value, PollOption::getId)) {
			if (value != null) value.linkSelections(this);
			return;
		}
		PollOption previous = pollOption;
		pollOption = value;
		if (previous != null) previous.unlinkSelections(this);
		if (value != null) value.linkSelections(this);
	}

	private void validateVoter(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ voter không được trống");
		if (value != null) value.getPollSelectionsByVoter().size();
		if (voter != null) voter.getPollSelectionsByVoter().size();
	}

	public boolean referencesVoter(@Nullable User value) {
		return sameRow(voter, value, User::getId);
	}

	public void changeVoter(@Nullable User value) {
		validateVoter(value);
		if (sameRow(voter, value, User::getId)) {
			if (value != null) value.linkPollSelectionsByVoter(this);
			return;
		}
		User previous = voter;
		voter = value;
		if (previous != null) previous.unlinkPollSelectionsByVoter(this);
		if (value != null) value.linkPollSelectionsByVoter(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	/** Creates a selection without initializing inverse collections on PollOption or User. */
	public static PollSelection of(PollOption option, User voter) {
		Objects.requireNonNull(option, "Quan hệ pollOption không được trống");
		Objects.requireNonNull(voter, "Quan hệ voter không được trống");
		PollSelection s = new PollSelection();
		s.pollOption = option;
		s.voter = voter;
		return s;
	}
}
