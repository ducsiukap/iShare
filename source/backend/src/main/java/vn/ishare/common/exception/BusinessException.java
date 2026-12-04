package vn.ishare.common.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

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

	public BusinessException with(String key, Object value) {
		Map<String, Object> copy = new LinkedHashMap<>(details);
		copy.put(Objects.requireNonNull(key), value);
		return new BusinessException(errorCode, getMessage(), copy);
	}
}
