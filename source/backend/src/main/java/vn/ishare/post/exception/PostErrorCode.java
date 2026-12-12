package vn.ishare.post.exception;

import org.springframework.http.HttpStatus;
import vn.ishare.common.exception.ErrorCode;

public enum PostErrorCode implements ErrorCode {
	SUMMARY_TOO_SHORT(HttpStatus.valueOf(422), "Bài viết cần tối thiểu 300 từ để tóm tắt");

	private final HttpStatus status;
	private final String message;

	PostErrorCode(HttpStatus status, String message) {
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
}
