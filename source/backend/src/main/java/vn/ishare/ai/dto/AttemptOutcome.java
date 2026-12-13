package vn.ishare.ai.dto;

import java.util.Objects;
import org.jspecify.annotations.Nullable;
import vn.ishare.ai.enums.AttemptStatus;

/** Outcome of a single outbound provider attempt. */
public record AttemptOutcome<T>(
	AttemptStatus status,
	@Nullable T value,
	@Nullable String raw,
	@Nullable String errorCode
) {

	public AttemptOutcome {
		Objects.requireNonNull(status, "status must not be null");
	}

	public static <T> AttemptOutcome<T> success(T value, @Nullable String raw) {
		return new AttemptOutcome<>(AttemptStatus.SUCCESS, value, raw, null);
	}

	public static <T> AttemptOutcome<T> aiOff() {
		return new AttemptOutcome<>(AttemptStatus.AI_OFF, null, null, null);
	}

	public static <T> AttemptOutcome<T> providerError(@Nullable String errorCode) {
		return new AttemptOutcome<>(AttemptStatus.PROVIDER_ERROR, null, null, errorCode);
	}

	public static <T> AttemptOutcome<T> timeout() {
		return new AttemptOutcome<>(AttemptStatus.TIMEOUT, null, null, "PROVIDER_TIMEOUT");
	}

	public static <T> AttemptOutcome<T> invalidOutput(@Nullable String raw, @Nullable String errorCode) {
		return new AttemptOutcome<>(AttemptStatus.INVALID_OUTPUT, null, raw, errorCode);
	}

	public boolean isSuccess() {
		return status == AttemptStatus.SUCCESS;
	}
}
