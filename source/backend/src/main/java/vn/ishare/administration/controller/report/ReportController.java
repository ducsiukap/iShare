package vn.ishare.administration.controller.report;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import vn.ishare.administration.dto.request.SubmitReportRequest;
import vn.ishare.administration.enums.ReportReason;
import vn.ishare.administration.enums.ReportTargetType;
import vn.ishare.administration.dto.response.ReportReceipt;
import vn.ishare.administration.service.interfaces.report.ReportService;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;

@RestController
@RequestMapping(ApiPaths.V1 + "/reports")
public class ReportController {

	private final ReportService reports;

	public ReportController(ReportService reports) {
		this.reports = reports;
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<ReportReceipt>> submit(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor,
		@Valid @RequestBody SubmitReportRequest request) {
		ReportReceipt receipt = reports.submit(actor, request.targetType(), request.targetId(), request.reason(), request.description());
		return ResponseEntity.status(201).header("Cache-Control", "no-store")
			.body(new ApiResponse<>(201, "Cảm ơn bạn đã báo cáo. Chúng tôi sẽ xem xét.", receipt));
	}

	/** The form used by the report dialog: the fields plus up to 3 evidence images (BR-M08-03). */
	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ApiResponse<ReportReceipt>> submitWithEvidence(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor,
		@RequestParam("targetType") ReportTargetType targetType,
		@RequestParam("targetId") long targetId,
		@RequestParam("reason") ReportReason reason,
		@RequestParam(name = "description", required = false) @Nullable String description,
		@RequestParam(name = "evidences", required = false) @Nullable List<MultipartFile> evidences) {
		ReportReceipt receipt = reports.submit(actor, targetType, targetId, reason, description, evidences == null ? List.of() : evidences);
		return ResponseEntity.status(201).header("Cache-Control", "no-store")
			.body(new ApiResponse<>(201, "Cảm ơn bạn đã báo cáo. Chúng tôi sẽ xem xét.", receipt));
	}
}
