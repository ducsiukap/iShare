package vn.ishare.common.util.time;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.Objects;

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
