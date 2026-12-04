package vn.ishare.common.util.time;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.enums.StatPeriod;

/** Calendar boundaries in Vietnam, returned as UTC instants for persistence and queries. */
public final class BusinessTime {

	private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private final Clock clock;

	public BusinessTime(Clock clock) {
		this.clock = Objects.requireNonNull(clock);
	}

	public ZoneId zone() {
		return BUSINESS_ZONE;
	}

	public LocalDate today() {
		return LocalDate.now(clock.withZone(BUSINESS_ZONE));
	}

	/**
	 * Inclusive lower bound per FR-M15-01.18: 7/30 calendar days include today.
	 * ALL_TIME returns null: callers must omit the lower-bound predicate, not compare a timestamp to null.
	 */
	public @Nullable Instant from(StatPeriod period) {
		Objects.requireNonNull(period);
		LocalDate date = today();
		return switch (period) {
			case TODAY -> date.atStartOfDay(BUSINESS_ZONE).toInstant();
			case LAST_7_DAYS -> date.minusDays(6).atStartOfDay(BUSINESS_ZONE).toInstant();
			case LAST_30_DAYS -> date.minusDays(29).atStartOfDay(BUSINESS_ZONE).toInstant();
			case ALL_TIME -> null;
		};
	}

	public Instant startOfDay(Instant instant) {
		return localDate(instant).atStartOfDay(BUSINESS_ZONE).toInstant();
	}

	public Instant startOfWeek(Instant instant) {
		return localDate(instant).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
			.atStartOfDay(BUSINESS_ZONE).toInstant();
	}

	public Instant startOfMonth(Instant instant) {
		return localDate(instant).withDayOfMonth(1).atStartOfDay(BUSINESS_ZONE).toInstant();
	}

	private LocalDate localDate(Instant instant) {
		return Objects.requireNonNull(instant).atZone(BUSINESS_ZONE).toLocalDate();
	}
}
