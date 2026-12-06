package vn.ishare.statistics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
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
import vn.ishare.statistics.entity.LeaderboardEntry;
import vn.ishare.statistics.enums.LeaderboardPeriod;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "leaderboards")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Leaderboard {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "period", nullable = false, unique = true, length = 30)
	private LeaderboardPeriod period;

	@Column(name = "period_start", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant periodStart;

	@Column(name = "computed_at", nullable = false, columnDefinition = "timestamptz")
	private Instant computedAt;

	@OneToMany(mappedBy = "leaderboard", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<LeaderboardEntry> entries = new ArrayList<>();

	public Leaderboard(
		LeaderboardPeriod period,
		@Nullable Instant periodStart,
		Instant computedAt) {
		Objects.requireNonNull(period, "Trường period không được trống");
		Objects.requireNonNull(computedAt, "Trường computedAt không được trống");
		this.period = period;
		this.periodStart = periodStart;
		this.computedAt = computedAt;
	}

	public List<LeaderboardEntry> getEntries() {
		return Collections.unmodifiableList(entries);
	}

	public void addToEntries(LeaderboardEntry value) {
		Objects.requireNonNull(value).changeLeaderboard(this);
	}

	public void removeFromEntries(LeaderboardEntry value) {
		Objects.requireNonNull(value);
		if (value.referencesLeaderboard(this)) value.changeLeaderboard(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkEntries(LeaderboardEntry value) {
		Objects.requireNonNull(value);
		if (!value.referencesLeaderboard(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (entries.stream().noneMatch(item -> sameRow(item, value, LeaderboardEntry::getId))) entries.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkEntries(LeaderboardEntry value) {
		Objects.requireNonNull(value);
		if (value.referencesLeaderboard(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (entries.stream().anyMatch(item -> sameRow(item, value, LeaderboardEntry::getId) && item.referencesLeaderboard(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		entries.removeIf(item -> sameRow(item, value, LeaderboardEntry::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
