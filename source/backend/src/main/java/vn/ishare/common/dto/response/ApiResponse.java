package vn.ishare.common.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Objects;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

/** Business JSON contract; not an automatic wrapper for files, SSE or OpenAPI. */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record ApiResponse<T>(int code, String message, T data) {

	public static <T> ResponseEntity<ApiResponse<T>> of(HttpStatusCode status, String message, T data) {
		Objects.requireNonNull(status);
		if (status.is1xxInformational() || status.value() == 204 || status.value() == 304) {
			throw new IllegalArgumentException("This HTTP status does not support a JSON envelope");
		}
		return ResponseEntity.status(status).body(new ApiResponse<>(status.value(), message, data));
	}
}
