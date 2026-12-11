package vn.ishare.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.ishare.common.config.properties.OpenApiProperties;
import vn.ishare.common.web.openapi.OpenApiResponseComponents;

/** Documentation only: no Security matcher, authentication provider or runtime response wrapping. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "springdoc.api-docs", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(OpenApiProperties.class)
public class OpenApiConfiguration {
	private static final String CONTRACT = """
		Quy ước JSON: {code, message, data}; code là số HTTP và khớp status thực tế.
		Không có dữ liệu thì data=null. Lỗi validation dùng data.errors với field/message.
		PageResponse dùng page từ 0; CursorPage có nextCursor=null khi hết trang.
		File, SSE, OAuth callback và tài liệu OpenAPI không được bọc envelope tự động.
		Các response lỗi trong components là mẫu để endpoint chọn dùng, không phải mọi API đều trả mọi lỗi.
		Swagger/OpenAPI vẫn theo Security hiện tại; cấu hình tài liệu không bật JWT/OAuth.
		""";

	@Bean
	OpenAPI ishareOpenApi(OpenApiProperties properties) {
		return new OpenAPI().openapi("3.0.3")
			.info(new Info().title(properties.title()).version(properties.version())
				.description(properties.description() + "\n\n" + CONTRACT.strip()))
			.components(OpenApiResponseComponents.create().addSecuritySchemes("bearerAuth",
                new io.swagger.v3.oas.models.security.SecurityScheme()
                    .type(io.swagger.v3.oas.models.security.SecurityScheme.Type.HTTP)
                    .scheme("bearer").bearerFormat("JWT")));
	}

    @Bean
    org.springdoc.core.customizers.OperationCustomizer trustedActorDocumentation() {
        return (operation, handler) -> {
            if (java.util.Arrays.stream(handler.getMethodParameters()).anyMatch(parameter ->
                    parameter.getParameterType() == vn.ishare.common.security.CurrentUser.class)) {
                operation.addSecurityItem(new io.swagger.v3.oas.models.security.SecurityRequirement().addList("bearerAuth"));
                operation.getResponses().addApiResponse("401", new io.swagger.v3.oas.models.responses.ApiResponse()
                    .$ref("#/components/responses/UNAUTHENTICATED"));
                operation.getResponses().addApiResponse("403", new io.swagger.v3.oas.models.responses.ApiResponse()
                    .$ref(OpenApiResponseComponents.ACCESS_DENIED));
            }
            return operation;
        };
    }
}
