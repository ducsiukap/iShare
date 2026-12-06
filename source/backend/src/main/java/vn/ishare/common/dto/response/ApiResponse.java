package vn.ishare.common.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Objects;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

/** Business JSON contract; not an automatic wrapper for files, SSE or OpenAPI. */
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(description = "Envelope JSON: code khớp HTTP status, message mô tả, data luôn có kể cả khi null")
public record ApiResponse<T>(
	@Schema(description = "Mã HTTP dạng số", example = "200", minimum = "200", maximum = "599",
		requiredMode = Schema.RequiredMode.REQUIRED) int code,
	@Schema(description = "Thông báo tiếng Việt", example = "Thành công",
		requiredMode = Schema.RequiredMode.REQUIRED) String message,
	@Schema(description = "Payload theo kiểu trả về của endpoint; null nếu không có dữ liệu", nullable = true,
		requiredMode = Schema.RequiredMode.REQUIRED) T data) {

	public static <T> ResponseEntity<ApiResponse<T>> of(HttpStatusCode status, String message, T data) {
		Objects.requireNonNull(status);
		if (status.is1xxInformational() || status.value() == 204 || status.value() == 304) {
			throw new IllegalArgumentException("This HTTP status does not support a JSON envelope");
		}
		return ResponseEntity.status(status).body(new ApiResponse<>(status.value(), message, data));
	}
}
