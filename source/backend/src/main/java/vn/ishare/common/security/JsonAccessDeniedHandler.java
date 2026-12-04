package vn.ishare.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.web.ApiResponseWriter;

/** Also handles CSRF denials, which occur before ExceptionTranslationFilter. */
@Component
public final class JsonAccessDeniedHandler implements AccessDeniedHandler {
	private final ApiResponseWriter writer;
	private final JsonAuthenticationEntryPoint entryPoint;
	private final AuthenticationTrustResolverImpl trustResolver = new AuthenticationTrustResolverImpl();

	public JsonAccessDeniedHandler(ApiResponseWriter writer, JsonAuthenticationEntryPoint entryPoint) {
		this.writer = writer;
		this.entryPoint = entryPoint;
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
		AccessDeniedException exception) throws IOException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || trustResolver.isAnonymous(authentication)) {
			entryPoint.commence(request, response, new InsufficientAuthenticationException("Authentication required"));
			return;
		}
		writer.write(response, CommonErrorCode.ACCESS_DENIED, null);
	}
}
