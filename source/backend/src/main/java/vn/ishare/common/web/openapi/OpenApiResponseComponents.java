package vn.ishare.common.web.openapi;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import vn.ishare.common.exception.CommonErrorCode;

/** OpenAPI 3.0 response templates, opt-in per operation. No controller/error behavior is changed. */
public final class OpenApiResponseComponents {
	public static final String ACCESS_DENIED = "#/components/responses/ACCESS_DENIED";
	public static final String INTERNAL_ERROR = "#/components/responses/INTERNAL_ERROR";
	private static final String JSON = "application/json";

	private OpenApiResponseComponents() {}

	public static Components create() {
		Components components = new Components();
		IntegerSchema statusCode = new IntegerSchema();
		statusCode.setMinimum(BigDecimal.valueOf(400));
		statusCode.setMaximum(BigDecimal.valueOf(599));
		statusCode.setDescription("Mã HTTP dạng số, khớp status response");
		components.addSchemas("ApiErrorResponse", envelope(statusCode, new ObjectSchema().nullable(true)));

		ObjectSchema detail = new ObjectSchema();
		detail.addProperty("field", new StringSchema().description("Tên trường hoặc đối tượng không hợp lệ"));
		detail.addProperty("message", new StringSchema().description("Mô tả an toàn, không chứa giá trị bị từ chối"));
		detail.setRequired(List.of("field", "message"));
		components.addSchemas("ValidationErrorDetail", detail);
		ObjectSchema validationData = new ObjectSchema();
		validationData.addProperty("errors", new ArraySchema().items(ref("ValidationErrorDetail")));
		validationData.setRequired(List.of("errors"));
		IntegerSchema validationCode = new IntegerSchema();
		validationCode.setEnum(List.of(400));
		components.addSchemas("ValidationErrorResponse", envelope(validationCode, validationData));

		for (CommonErrorCode error : CommonErrorCode.values()) {
			boolean validation = error == CommonErrorCode.VALIDATION_FAILED;
			Object data = validation ? Map.of("errors", List.of(Map.of(
				"field", "name", "message", "Không được để trống"))) : null;
			if (error == CommonErrorCode.RATE_LIMITED) data = Map.of("retryAfterSeconds", 1);
			Map<String, Object> example = new LinkedHashMap<>();
			example.put("code", error.status().value());
			example.put("message", error.defaultMessage());
			example.put("data", data);
			ApiResponse response = new ApiResponse().description(error.defaultMessage())
				.content(new Content().addMediaType(JSON, new MediaType()
					.schema(ref(validation ? "ValidationErrorResponse" : "ApiErrorResponse")).example(example)));
			if (error == CommonErrorCode.RATE_LIMITED) {
				response.addHeaderObject("Retry-After", new Header()
					.description("Số giây chờ; có khi lỗi cung cấp retryAfterSeconds dương")
					.schema(new IntegerSchema().format("int64").minimum(BigDecimal.ONE)));
			}
			components.addResponses(error.name(), response);
		}
		return components;
	}

	private static ObjectSchema envelope(Schema<?> code, Schema<?> data) {
		ObjectSchema schema = new ObjectSchema();
		schema.addProperty("code", code);
		schema.addProperty("message", new StringSchema().description("Thông báo tiếng Việt an toàn"));
		schema.addProperty("data", data);
		schema.setRequired(List.of("code", "message", "data"));
		return schema;
	}

	private static Schema<?> ref(String name) { return new Schema<>().$ref("#/components/schemas/" + name); }
}
