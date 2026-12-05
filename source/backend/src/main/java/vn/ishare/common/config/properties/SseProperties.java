package vn.ishare.common.config.properties;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Startup resource budgets for SSE admission, bounded delivery and transport lifecycle. */
@Validated
@ConfigurationProperties("app.sse")
public record SseProperties(
	@Positive int maxConnections,
	@Positive int maxConnectionsPerUser,
	@NotNull Duration connectionTimeout,
	@NotNull Duration initializationTimeout,
	@NotNull Duration heartbeatInterval,
	@Positive int maxPendingEventsPerConnection,
	@Positive long maxPendingBytesPerConnection,
	@Min(value = 3, message = "Dung lượng khung SSE phải chứa được heartbeat tối thiểu 3 byte") int maxEventBytes,
	@Positive int sendConcurrency,
	@NotNull Duration shutdownGrace) {

	@AssertTrue(message = "SSE durations must be positive whole milliseconds within the supported range")
	public boolean isDurationRangeValid() {
		return validDuration(connectionTimeout) && validDuration(initializationTimeout)
			&& validDuration(heartbeatInterval) && validDuration(shutdownGrace);
	}

	@AssertTrue(message = "SSE heartbeat and initialization timeout must be shorter than connection timeout")
	public boolean isConnectionTimingValid() {
		if (connectionTimeout == null || heartbeatInterval == null || initializationTimeout == null) return true;
		return heartbeatInterval.compareTo(connectionTimeout) < 0
			&& initializationTimeout.compareTo(connectionTimeout) < 0;
	}

	@AssertTrue(message = "SSE event must fit the pending byte budget and the total byte budget must fit a long")
	public boolean isByteBudgetValid() {
		if (maxConnections <= 0 || maxPendingBytesPerConnection <= 0 || maxEventBytes <= 0) return true;
		return maxEventBytes <= maxPendingBytesPerConnection
			&& maxPendingBytesPerConnection <= Long.MAX_VALUE / maxConnections;
	}

	private static boolean validDuration(Duration value) {
		if (value == null) return true; // @NotNull reports missing settings separately.
		try {
			return value.toMillis() > 0 && value.getNano() % 1_000_000 == 0;
		} catch (ArithmeticException overflow) {
			return false;
		}
	}
}
