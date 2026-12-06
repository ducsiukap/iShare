package vn.ishare.common.exception;

import org.springframework.http.HttpStatus;

/** Modules implement their own errors; enum names are internal, never wire codes. */
public interface ErrorCode {
	HttpStatus status();
	String defaultMessage();
}
