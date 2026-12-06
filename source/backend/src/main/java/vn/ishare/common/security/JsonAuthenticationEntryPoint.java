package vn.ishare.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.web.ApiResponseWriter;

@Component
public final class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {
	private final ApiResponseWriter writer;

	public JsonAuthenticationEntryPoint(ApiResponseWriter writer) { this.writer = writer; }

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
		AuthenticationException exception) throws IOException {
		writer.write(response, CommonErrorCode.UNAUTHENTICATED, null);
	}
}
