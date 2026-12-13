package vn.ishare.group.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.group.dto.request.CreateGroupRequest;
import vn.ishare.group.dto.response.CreatedGroupView;
import vn.ishare.group.dto.response.GroupDeletionView;
import vn.ishare.group.dto.response.GroupDirectoryPage;
import vn.ishare.group.dto.response.GroupSettingsView;
import vn.ishare.group.dto.response.GroupView;
import vn.ishare.group.service.interfaces.GroupQueryService;
import vn.ishare.group.service.interfaces.GroupService;

@RestController
@RequestMapping(ApiPaths.V1 + "/groups")
public class GroupController {

	private final GroupService groupService;
	private final GroupQueryService queryService;

	public GroupController(GroupService groupService, GroupQueryService queryService) {
		this.groupService = groupService;
		this.queryService = queryService;
	}

	@PostMapping
	public ResponseEntity<ApiResponse<CreatedGroupView>> create(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@Valid @RequestBody CreateGroupRequest request) {
		CreatedGroupView view = groupService.create(actor, request);
		return ApiResponse.of(HttpStatus.CREATED, "Đã tạo nhóm", view);
	}

	@GetMapping
	public ResponseEntity<ApiResponse<GroupDirectoryPage>> list(
		HttpServletRequest request,
		@RequestParam(required = false) @Nullable String cursor,
		@RequestParam(defaultValue = "20") int limit) {
		CurrentUser viewer = optionalViewer(request);
		GroupDirectoryPage page = queryService.directory(viewer, cursor, limit);
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Thành công", page));
	}

	@GetMapping("/{groupId}")
	public ResponseEntity<ApiResponse<GroupView>> get(
		HttpServletRequest request,
		@PathVariable long groupId,
		@RequestParam(required = false) @Nullable String cursor) {
		CurrentUser viewer = optionalViewer(request);
		GroupView view = queryService.view(viewer, groupId, cursor);
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Thành công", view));
	}

	@GetMapping("/{groupId}/settings")
	public ResponseEntity<ApiResponse<GroupSettingsView>> getSettings(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId) {
		return ApiResponse.of(HttpStatus.OK, "Thành công", groupService.getSettings(actor, groupId));
	}

	@DeleteMapping("/{groupId}")
	public ResponseEntity<ApiResponse<GroupDeletionView>> delete(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long groupId) {
		return ApiResponse.of(HttpStatus.OK, "Đã xóa nhóm", groupService.delete(actor, groupId));
	}

	private static @Nullable CurrentUser optionalViewer(HttpServletRequest request) {
		Object state = request.getAttribute(CurrentUser.class.getName());
		return state instanceof CurrentUser verified ? verified : null;
	}
}
