package vn.ishare.common.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

public enum CommonErrorCode implements ErrorCode {
	BAD_REQUEST(HttpStatus.BAD_REQUEST, "Dữ liệu yêu cầu không hợp lệ"),
	VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Dữ liệu gửi lên không hợp lệ"),
	UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Chưa xác thực hoặc phiên xác thực không hợp lệ"),
	ACCESS_DENIED(HttpStatus.FORBIDDEN, "Không đủ quyền thực hiện thao tác"),
	FEATURE_DISABLED(HttpStatus.FORBIDDEN, "Tính năng đang tạm tắt"),
	NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy tài nguyên"),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Phương thức HTTP không được hỗ trợ"),
	CONFLICT(HttpStatus.CONFLICT, "Xung đột trạng thái dữ liệu"),
    GONE(HttpStatus.GONE, "Tài nguyên đã hết hạn"),
	PAYLOAD_TOO_LARGE(HttpStatus.valueOf(413), "Dữ liệu vượt dung lượng cho phép"),
	UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Định dạng dữ liệu không được hỗ trợ"),
	RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Thao tác quá nhanh, vui lòng thử lại sau"),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Có lỗi hệ thống, vui lòng thử lại sau"),
	NOT_IMPLEMENTED(HttpStatus.NOT_IMPLEMENTED, "Chức năng chưa được triển khai"),
	SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Dịch vụ tạm thời không khả dụng");

	private final HttpStatus status;
	private final String message;

	CommonErrorCode(HttpStatus status, String message) {
		this.status = status;
		this.message = message;
	}

	@Override public HttpStatus status() { return status; }
	@Override public String defaultMessage() { return message; }

	public static String messageFor(HttpStatusCode status) {
		if (status.is5xxServerError()) return INTERNAL_ERROR.defaultMessage();
		for (CommonErrorCode error : values()) {
			if (error.status.value() == status.value()) return error.message;
		}
		return "Yêu cầu không thể thực hiện";
	}
}
