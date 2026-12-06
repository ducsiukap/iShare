package vn.ishare.common.web;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.exception.ErrorCode;

/** Shared JSON writer for errors outside MVC, including Security and CORS rejection. */
@Component
public final class ApiResponseWriter {
	private final ObjectMapper mapper;

	public ApiResponseWriter(ObjectMapper mapper) { this.mapper = mapper; }

	public void write(HttpServletResponse response, ErrorCode error, Object data) throws IOException {
		if (response.isCommitted()) return;
		response.resetBuffer();
		response.setHeader("Content-Length", null);
		response.setStatus(error.status().value());
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		mapper.writeValue(response.getOutputStream(),
			new ApiResponse<>(error.status().value(), error.defaultMessage(), data));
	}

	public void write(ServerHttpResponse response, ErrorCode error, Object data) throws IOException {
		if (response instanceof ServletServerHttpResponse servlet && servlet.getServletResponse().isCommitted()) return;
		response.setStatusCode(error.status());
		response.getHeaders().setContentType(new MediaType(MediaType.APPLICATION_JSON, StandardCharsets.UTF_8));
		mapper.writeValue(response.getBody(), new ApiResponse<>(error.status().value(), error.defaultMessage(), data));
	}
}
