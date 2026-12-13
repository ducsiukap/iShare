package vn.ishare.administration.service.sanction;

import java.time.Duration;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.WarningLevel;

/**
 * Policy constants and arithmetic for warnings and bans. Pure: no clock, no database. The values
 * are deployment-time constants, never configurable through the UI.
 */
public final class SanctionPolicy {

	/** Warning count at which the level is HEAVY; also the ceiling a user cannot exceed. */
	public static final int HEAVY_THRESHOLD = 5;
	public static final int TEMPORARY_BAN_FIRST_DAYS = 30;
	public static final int TEMPORARY_BAN_SECOND_DAYS = 90;

	private SanctionPolicy() { }

	/** The count a warning-status row settles at after a step-down or a clean slate. */
	public record Standing(int count, @Nullable Instant probationEndsAt) {
		public WarningLevel level() {
			return levelFor(count);
		}
	}

	/** 0 → CLEAN, 1–2 → LIGHT, 3–4 → MEDIUM, 5 → HEAVY. */
	public static WarningLevel levelFor(int count) {
		if (count < 0) throw new IllegalArgumentException("Số lần cảnh cáo không âm");
		if (count == 0) return WarningLevel.CLEAN;
		if (count <= 2) return WarningLevel.LIGHT;
		if (count < HEAVY_THRESHOLD) return WarningLevel.MEDIUM;
		return WarningLevel.HEAVY;
	}

	public static boolean isAtCeiling(int count) {
		return count >= HEAVY_THRESHOLD;
	}

	/** LIGHT 7 days, MEDIUM 10, HEAVY 15; each N × 24 hours. CLEAN has none. */
	public static @Nullable Duration probationFor(WarningLevel level) {
		return switch (level) {
			case CLEAN -> null;
			case LIGHT -> Duration.ofHours(7 * 24L);
			case MEDIUM -> Duration.ofHours(10 * 24L);
			case HEAVY -> Duration.ofHours(15 * 24L);
		};
	}

	/** The highest count of a level: what a step-down lands on. */
	static int ceilingCountOf(WarningLevel level) {
		return switch (level) {
			case CLEAN -> 0;
			case LIGHT -> 2;
			case MEDIUM -> 4;
			case HEAVY -> HEAVY_THRESHOLD;
		};
	}

	/** The state right after a warning: a new count and a probation that restarts at {@code now}. */
	public static Standing afterWarning(int newCount, Instant now) {
		Duration probation = probationFor(levelFor(newCount));
		return new Standing(newCount, probation == null ? null : now.plus(probation));
	}

	/**
	 * Applies every probation that has already ended. A job can lag, so this runs at warn time and at
	 * read time as well. Each step-down starts the lower level's probation at the end of the previous
	 * one, which keeps the result independent of when the job ran.
	 */
	public static Standing decay(int count, @Nullable Instant probationEndsAt, Instant now) {
		int current = count;
		Instant ends = probationEndsAt;
		while (current > 0 && ends != null && !now.isBefore(ends)) {
			WarningLevel lower = switch (levelFor(current)) {
				case HEAVY -> WarningLevel.MEDIUM;
				case MEDIUM -> WarningLevel.LIGHT;
				default -> WarningLevel.CLEAN;
			};
			current = ceilingCountOf(lower);
			Duration probation = probationFor(lower);
			ends = probation == null ? null : ends.plus(probation);
		}
		if (current == 0) ends = null;
		return new Standing(current, ends);
	}

	/** Days of the next temporary ban from the number of earlier bans: 0 → 30, 1 → 90, 2+ → permanent (null). */
	public static @Nullable Integer nextBanDays(long earlierBans) {
		if (earlierBans < 0) throw new IllegalArgumentException("Số ban không âm");
		if (earlierBans == 0) return TEMPORARY_BAN_FIRST_DAYS;
		if (earlierBans == 1) return TEMPORARY_BAN_SECOND_DAYS;
		return null;
	}

	/** Exactly N × 24 hours, never calendar days. */
	public static Instant banEnds(Instant startedAt, int days) {
		return startedAt.plus(Duration.ofHours(days * 24L));
	}
}
