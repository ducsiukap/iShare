package vn.ishare.common.exception;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import vn.ishare.common.dto.response.ApiResponse;

/** Explicit JSON errors before commit; never append an envelope to an already-started stream/file. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
	private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

	@ExceptionHandler(BusinessException.class)
	@Nullable ResponseEntity<ApiResponse<Object>> handleBusiness(BusinessException error, WebRequest request) {
		if (isCommitted(request)) return null;
		ResponseEntity<ApiResponse<Object>> response = jsonError(error.errorCode(), error.getMessage(),
			error.details().isEmpty() ? null : error.details());
		if (error.errorCode().status().value() == 429
			&& error.details().get("retryAfterSeconds") instanceof Long seconds && seconds > 0) {
			return ResponseEntity.status(response.getStatusCode())
				.headers(response.getHeaders())
				.header(HttpHeaders.RETRY_AFTER, Long.toString(seconds)).body(response.getBody());
		}
		return response;
	}

	@ExceptionHandler(AccessDeniedException.class)
	@Nullable ResponseEntity<ApiResponse<Object>> handleAccessDenied(AccessDeniedException error, WebRequest request) {
		if (isCommitted(request)) return null;
		return jsonError(CommonErrorCode.ACCESS_DENIED, CommonErrorCode.ACCESS_DENIED.defaultMessage(), null);
	}

	@ExceptionHandler(AuthenticationException.class)
	@Nullable ResponseEntity<ApiResponse<Object>> handleAuthentication(AuthenticationException error, WebRequest request) {
		if (isCommitted(request)) return null;
		return jsonError(CommonErrorCode.UNAUTHENTICATED, CommonErrorCode.UNAUTHENTICATED.defaultMessage(), null);
	}

	@ExceptionHandler(Exception.class)
	@Nullable ResponseEntity<ApiResponse<Object>> handleUnexpected(Exception error, WebRequest request) {
		LOG.error("Unhandled request exception", error);
		if (isCommitted(request)) return null;
		return jsonError(CommonErrorCode.INTERNAL_ERROR, CommonErrorCode.INTERNAL_ERROR.defaultMessage(), null);
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException error,
		HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		if (isCommitted(request)) return null;
		List<ValidationError> errors = new ArrayList<>();
		error.getBindingResult().getFieldErrors().forEach(field ->
			errors.add(new ValidationError(field.getField(), safeValidationMessage(field.getDefaultMessage()))));
		error.getBindingResult().getGlobalErrors().forEach(global ->
			errors.add(new ValidationError(global.getObjectName(), safeValidationMessage(global.getDefaultMessage()))));
		return new ResponseEntity<>(new ApiResponse<>(status.value(), CommonErrorCode.VALIDATION_FAILED.defaultMessage(),
			Map.of("errors", errors)), jsonHeaders(headers), status);
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleExceptionInternal(Exception error, @Nullable Object body,
		HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		if (isCommitted(request)) return null;
		if (status.is5xxServerError()) LOG.error("MVC request processing failed", error);
		// Never forward Spring ProblemDetail or parser/rejected-value diagnostics to clients.
		return new ResponseEntity<>(new ApiResponse<>(status.value(), CommonErrorCode.messageFor(status), null), jsonHeaders(headers), status);
	}

	private static ResponseEntity<ApiResponse<Object>> jsonError(ErrorCode code, String message, @Nullable Object data) {
		// Explicit JSON avoids inheriting a failed controller's text/event-stream produces constraint.
		return ResponseEntity.status(code.status()).contentType(MediaType.APPLICATION_JSON)
			.body(new ApiResponse<>(code.status().value(), message, data));
	}

	private static HttpHeaders jsonHeaders(HttpHeaders original) {
		HttpHeaders headers = new HttpHeaders();
		headers.putAll(original);
		headers.setContentType(MediaType.APPLICATION_JSON);
		return headers;
	}

	private static boolean isCommitted(WebRequest request) {
		return request instanceof ServletWebRequest servletRequest && servletRequest.getResponse() != null
			&& servletRequest.getResponse().isCommitted();
	}

	private String safeValidationMessage(@Nullable String message) {
		return message == null ? "Giá trị không hợp lệ" : message;
	}

	public record ValidationError(String field, String message) { }
}
