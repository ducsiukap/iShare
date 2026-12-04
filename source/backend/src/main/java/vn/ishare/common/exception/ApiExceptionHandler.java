package vn.ishare.common.exception;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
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

/** Formats errors only; successful response bodies retain their original transport. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
	private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

	@ExceptionHandler(BusinessException.class)
	ResponseEntity<ApiResponse<Object>> handleBusiness(BusinessException error) {
		ResponseEntity<ApiResponse<Object>> response = ApiResponse.of(error.errorCode().status(), error.getMessage(),
			error.details().isEmpty() ? null : error.details());
		if (error.errorCode().status().value() == 429
			&& error.details().get("retryAfterSeconds") instanceof Long seconds && seconds > 0) {
			return ResponseEntity.status(response.getStatusCode())
				.header(HttpHeaders.RETRY_AFTER, Long.toString(seconds)).body(response.getBody());
		}
		return response;
	}

	@ExceptionHandler(AccessDeniedException.class)
	ResponseEntity<ApiResponse<Object>> handleAccessDenied(AccessDeniedException error) {
		return ApiResponse.of(CommonErrorCode.ACCESS_DENIED.status(), CommonErrorCode.ACCESS_DENIED.defaultMessage(), null);
	}

	@ExceptionHandler(AuthenticationException.class)
	ResponseEntity<ApiResponse<Object>> handleAuthentication(AuthenticationException error) {
		return ApiResponse.of(CommonErrorCode.UNAUTHENTICATED.status(), CommonErrorCode.UNAUTHENTICATED.defaultMessage(), null);
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<ApiResponse<Object>> handleUnexpected(Exception error) {
		LOG.error("Unhandled request exception", error);
		return ApiResponse.of(CommonErrorCode.INTERNAL_ERROR.status(), CommonErrorCode.INTERNAL_ERROR.defaultMessage(), null);
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException error,
		HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<ValidationError> errors = new ArrayList<>();
		error.getBindingResult().getFieldErrors().forEach(field ->
			errors.add(new ValidationError(field.getField(), safeValidationMessage(field.getDefaultMessage()))));
		error.getBindingResult().getGlobalErrors().forEach(global ->
			errors.add(new ValidationError(global.getObjectName(), safeValidationMessage(global.getDefaultMessage()))));
		return new ResponseEntity<>(new ApiResponse<>(status.value(), CommonErrorCode.VALIDATION_FAILED.defaultMessage(),
			Map.of("errors", errors)), headers, status);
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleExceptionInternal(Exception error, @Nullable Object body,
		HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		if (request instanceof ServletWebRequest servletRequest && servletRequest.getResponse() != null
			&& servletRequest.getResponse().isCommitted()) return null;
		if (status.is5xxServerError()) LOG.error("MVC request processing failed", error);
		// Never forward Spring ProblemDetail or parser/rejected-value diagnostics to clients.
		return new ResponseEntity<>(new ApiResponse<>(status.value(), CommonErrorCode.messageFor(status), null), headers, status);
	}

	private String safeValidationMessage(@Nullable String message) {
		return message == null ? "Giá trị không hợp lệ" : message;
	}

	public record ValidationError(String field, String message) { }
}
