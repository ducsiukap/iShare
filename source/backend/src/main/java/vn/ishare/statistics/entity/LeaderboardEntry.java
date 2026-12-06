package vn.ishare.statistics.entity;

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
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.statistics.entity.Leaderboard;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.GradeLevel;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "leaderboard_entries")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LeaderboardEntry {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "period_points", nullable = false)
	private int periodPoints;

	@Column(name = "rank", nullable = false)
	private int rank;

	@Enumerated(EnumType.STRING)
	@Column(name = "grade_level", nullable = true, length = 30)
	private @Nullable GradeLevel gradeLevel;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "leaderboard_id", nullable = false)
	private @Nullable Leaderboard leaderboard;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private @Nullable User user;

	public LeaderboardEntry(
		int periodPoints,
		int rank,
		@Nullable GradeLevel gradeLevel,
		Leaderboard leaderboard,
		User user) {
		validateLeaderboard(leaderboard);
		validateUser(user);
		this.periodPoints = periodPoints;
		this.rank = rank;
		this.gradeLevel = gradeLevel;
		changeLeaderboard(leaderboard);
		changeUser(user);
	}

	private void validateLeaderboard(@Nullable Leaderboard value) {
		Objects.requireNonNull(value, "Quan hệ leaderboard không được trống");
		if (value != null) value.getEntries().size();
		if (leaderboard != null) leaderboard.getEntries().size();
	}

	public boolean referencesLeaderboard(@Nullable Leaderboard value) {
		return sameRow(leaderboard, value, Leaderboard::getId);
	}

	public void changeLeaderboard(@Nullable Leaderboard value) {
		validateLeaderboard(value);
		if (sameRow(leaderboard, value, Leaderboard::getId)) {
			if (value != null) value.linkEntries(this);
			return;
		}
		Leaderboard previous = leaderboard;
		leaderboard = value;
		if (previous != null) previous.unlinkEntries(this);
		if (value != null) value.linkEntries(this);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null) value.getLeaderboardEntriesByUser().size();
		if (user != null) user.getLeaderboardEntriesByUser().size();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null) value.linkLeaderboardEntriesByUser(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null) previous.unlinkLeaderboardEntriesByUser(this);
		if (value != null) value.linkLeaderboardEntriesByUser(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
