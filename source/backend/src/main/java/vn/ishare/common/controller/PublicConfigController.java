package vn.ishare.common.controller;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.common.web.openapi.OpenApiResponseComponents;

@RestController
@RequestMapping(ApiPaths.V1 + "/config")
@Tag(name = "common", description = "API dùng chung")
public class PublicConfigController {
	private static final String CONFIG_EXAMPLE = """
		{"code":200,"message":"Thành công","data":{
		  "AI_ENABLED":true,"AI_SEARCH":true,"AI_MODERATION":true,"AI_TOPIC_SUGGESTION":true,
		  "MAINTENANCE_MODE":false,"REGISTRATION_PAUSED":false,
		  "GROUP_ENABLED":true,"CHAT_ENABLED":true,"GAMIFICATION_ENABLED":true}}
		""";
	private final FeatureSwitchService service;
	public PublicConfigController(FeatureSwitchService service) { this.service = service; }

	@GetMapping("/public")
	@Operation(operationId = "getPublicConfig", summary = "Đọc các công tắc công khai",
		description = "Không yêu cầu token. Trả đủ chín công tắc có hiệu lực, không chứa credentials. CORS vẫn theo allowlist.",
		responses = {
			@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Thành công",
				useReturnTypeSchema = true, content = @Content(mediaType = "application/json",
					examples = @ExampleObject(name = "initialConfig", value = CONFIG_EXAMPLE))),
			@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", ref = OpenApiResponseComponents.ACCESS_DENIED),
			@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", ref = OpenApiResponseComponents.INTERNAL_ERROR)
		})
	public ResponseEntity<ApiResponse<Map<ConfigSwitchName, Boolean>>> publicConfig() {
		return ApiResponse.of(HttpStatus.OK, "Thành công", service.publicConfig());
	}
}
