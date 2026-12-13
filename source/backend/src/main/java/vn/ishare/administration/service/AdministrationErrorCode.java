package vn.ishare.administration.service;

import org.springframework.http.HttpStatus;

import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.ErrorCode;

/**
 * Case-handling conflicts. All four are 409, so the wire envelope tells them apart by
 * {@code data.error}; use {@link #exception()} rather than building the exception by hand.
 */
public enum AdministrationErrorCode implements ErrorCode {
	CASE_ALREADY_CONCLUDED(HttpStatus.CONFLICT, "Vụ này đã được kết luận."),
	CASE_HELD_BY_OTHER(HttpStatus.CONFLICT, "Vụ đang được người khác giữ."),
	BAN_REQUIRED(HttpStatus.CONFLICT, "Người này đã ở mức cảnh cáo cao nhất, không thể cảnh cáo thêm. Hãy ban tài khoản."),
	BAN_REQUEST_PENDING(HttpStatus.CONFLICT, "Vụ đang có yêu cầu ban, chưa thể kết luận \"Có xử lý\". Hãy ban tài khoản trước.");

	private final HttpStatus status;
	private final String message;

	AdministrationErrorCode(HttpStatus status, String message) {
		this.status = status;
		this.message = message;
	}

	@Override
	public HttpStatus status() {
		return status;
	}

	@Override
	public String defaultMessage() {
		return message;
	}

	public BusinessException exception() {
		return new BusinessException(this).with("error", name());
	}
}
