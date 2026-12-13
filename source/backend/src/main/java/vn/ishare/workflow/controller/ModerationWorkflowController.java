package vn.ishare.workflow.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import vn.ishare.administration.dto.request.BanRequest;
import vn.ishare.administration.dto.request.ConcludeRequest;
import vn.ishare.administration.dto.request.WarnRequest;
import vn.ishare.administration.dto.response.BanResult;
import vn.ishare.administration.dto.response.ConclusionResult;
import vn.ishare.administration.dto.response.WarningResult;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.workflow.service.interfaces.ModerationWorkflowService;

/** Measures and the conclusion of a case. The path already limits these to Moderators and Admins. */
@RestController
public class ModerationWorkflowController {

	private final ModerationWorkflowService workflow;

	public ModerationWorkflowController(ModerationWorkflowService workflow) {
		this.workflow = workflow;
	}

	@PostMapping(ApiPaths.MOD + "/reports/{caseId}/warnings")
	public ResponseEntity<ApiResponse<WarningResult>> warn(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor, @PathVariable("caseId") long caseId,
		@Valid @RequestBody WarnRequest request) {
		WarningResult body = workflow.warn(actor, caseId, request.userId(), request.reason().strip());
		return created(new ApiResponse<>(201, "Đã cảnh cáo", body));
	}

	@PostMapping(ApiPaths.MOD + "/reports/{caseId}/bans")
	public ResponseEntity<ApiResponse<BanResult>> ban(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor, @PathVariable("caseId") long caseId,
		@Valid @RequestBody BanRequest request) {
		BanResult body = workflow.ban(actor, caseId, request.kind(), request.reason().strip());
		return created(new ApiResponse<>(201, "Đã ban tài khoản", body));
	}

	@PostMapping(ApiPaths.MOD + "/reports/{caseId}/conclude")
	public ResponseEntity<ApiResponse<ConclusionResult>> conclude(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor, @PathVariable("caseId") long caseId,
		@Valid @RequestBody ConcludeRequest request) {
		ConclusionResult body = workflow.conclude(actor, caseId, request.conclusion(), request.reason().strip());
		return ResponseEntity.ok().header("Cache-Control", "no-store").body(new ApiResponse<>(200, "Đã kết luận vụ", body));
	}

	private static <T> ResponseEntity<ApiResponse<T>> created(ApiResponse<T> body) {
		return ResponseEntity.status(201).header("Cache-Control", "no-store").body(body);
	}
}
