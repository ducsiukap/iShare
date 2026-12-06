package vn.ishare.common.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Explicit user-safe business errors; never pass raw provider/parser exception text. */
public final class BusinessException extends RuntimeException {
	private final ErrorCode errorCode;
	private final Map<String, Object> details;

	public BusinessException(ErrorCode errorCode) {
		this(errorCode, errorCode.defaultMessage());
	}

	public BusinessException(ErrorCode errorCode, String message) {
		this(errorCode, message, Map.of());
	}

	private BusinessException(ErrorCode errorCode, String message, Map<String, Object> details) {
		super(Objects.requireNonNull(message));
		this.errorCode = Objects.requireNonNull(errorCode);
		if (!errorCode.status().isError()) {
			throw new IllegalArgumentException("Business errors require a 4xx or 5xx status");
		}
		this.details = Collections.unmodifiableMap(new LinkedHashMap<>(details));
	}

	public ErrorCode errorCode() { return errorCode; }
	public Map<String, Object> details() { return details; }

	/** A 404 for a user-facing resource label, never raw SQL/provider/parser diagnostics. */
	public static BusinessException notFound(@Nullable String what) {
		return forLabel(CommonErrorCode.NOT_FOUND, what);
	}

	/** A 501 for an unimplemented capability; not a feature switch, permission or outage error. */
	public static BusinessException notImplemented(@Nullable String what) {
		return forLabel(CommonErrorCode.NOT_IMPLEMENTED, what);
	}

	private static BusinessException forLabel(CommonErrorCode code, @Nullable String what) {
		String message = code.defaultMessage();
		if (what != null && !what.isBlank()) message += ": " + what.strip();
		return new BusinessException(code, message);
	}

	public BusinessException with(String key, Object value) {
		Map<String, Object> copy = new LinkedHashMap<>(details);
		copy.put(Objects.requireNonNull(key), value);
		return new BusinessException(errorCode, getMessage(), copy);
	}
}
