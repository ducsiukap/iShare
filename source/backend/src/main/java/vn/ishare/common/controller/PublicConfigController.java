package vn.ishare.common.controller;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.common.web.ApiPaths;

@RestController
@RequestMapping(ApiPaths.V1 + "/config")
@Tag(name = "common")
public class PublicConfigController {
	private final FeatureSwitchService service;
	public PublicConfigController(FeatureSwitchService service) { this.service = service; }

	@GetMapping("/public")
	public ResponseEntity<ApiResponse<Map<ConfigSwitchName, Boolean>>> publicConfig() {
		return ApiResponse.of(HttpStatus.OK, "Thành công", service.publicConfig());
	}
}
