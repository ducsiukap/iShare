package vn.ishare.ai.client;

import vn.ishare.ai.enums.AttemptStatus;

/** Typed non-secret failure thrown by OpenAiClient.callOnce for timeout or provider errors. */
public class ProviderException extends RuntimeException {

	private final AttemptStatus status;
	private final String errorCode;

	public ProviderException(AttemptStatus status, String errorCode, String message) {
		super(message);
		this.status = status;
		this.errorCode = errorCode;
	}

	public static ProviderException timeout(String message) {
		return new ProviderException(AttemptStatus.TIMEOUT, "PROVIDER_TIMEOUT", message);
	}

	public static ProviderException providerError(String errorCode, String message) {
		return new ProviderException(AttemptStatus.PROVIDER_ERROR, errorCode, message);
	}

	public AttemptStatus getStatus() {
		return status;
	}

	public String getErrorCode() {
		return errorCode;
	}
}
