package vn.ishare.workflow.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.group.dto.request.GroupSettingsRequest;
import vn.ishare.group.dto.response.GroupSettingsView;
import vn.ishare.workflow.service.interfaces.GroupSettingsWorkflow;

@RestController
@RequestMapping(ApiPaths.V1 + "/groups")
public class GroupWorkflowController {

	private final GroupSettingsWorkflow settingsWorkflow;

	public GroupWorkflowController(GroupSettingsWorkflow settingsWorkflow) {
		this.settingsWorkflow = settingsWorkflow;
	}

	@PatchMapping("/{groupId}/settings")
	public ResponseEntity<ApiResponse<GroupSettingsView>> updateSettings(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId,
		@Valid @RequestBody GroupSettingsRequest request) {
		return ApiResponse.of(HttpStatus.OK, "Đã cập nhật cài đặt nhóm",
			settingsWorkflow.updateSettings(actor, groupId, request));
	}
}
