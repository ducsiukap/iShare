package vn.ishare.administration.controller.report;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import vn.ishare.administration.dto.response.CaseRow;
import vn.ishare.administration.dto.response.CaseView;
import vn.ishare.administration.dto.response.ClaimResult;
import vn.ishare.administration.enums.ReportTargetType;
import vn.ishare.administration.service.interfaces.report.ReportQueueService;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.dto.response.PageResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;

/** Queue, one case, and taking a case. The path already limits these to Moderators and Admins. */
@RestController
@RequestMapping(ApiPaths.MOD + "/reports")
public class ModReportController {

	private final ReportQueueService queue;

	public ModReportController(ReportQueueService queue) {
		this.queue = queue;
	}

	@GetMapping
	public ResponseEntity<ApiResponse<PageResponse<CaseRow>>> queue(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor,
		@RequestParam(name = "targetType", required = false) @Nullable ReportTargetType targetType,
		@RequestParam(name = "page", defaultValue = "0") int page,
		@RequestParam(name = "size", defaultValue = "20") int size) {
		return noStore(queue.queue(actor, targetType, page, size));
	}

	@GetMapping("/{caseId}")
	public ResponseEntity<ApiResponse<CaseView>> getCase(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor, @PathVariable("caseId") long caseId) {
		return noStore(queue.getCase(actor, caseId));
	}

	@PostMapping("/{caseId}/claim")
	public ResponseEntity<ApiResponse<ClaimResult>> claim(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor, @PathVariable("caseId") long caseId) {
		return noStore(queue.claim(actor, caseId));
	}

	private static <T> ResponseEntity<ApiResponse<T>> noStore(T data) {
		return ResponseEntity.ok().header("Cache-Control", "no-store").body(new ApiResponse<>(200, "Thành công", data));
	}
}
