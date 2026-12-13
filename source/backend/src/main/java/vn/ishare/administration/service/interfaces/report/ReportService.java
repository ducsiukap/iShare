package vn.ishare.administration.service.interfaces.report;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.web.multipart.MultipartFile;

import vn.ishare.administration.dto.response.ReportReceipt;
import vn.ishare.administration.enums.ReportReason;
import vn.ishare.administration.enums.ReportTargetType;
import vn.ishare.common.security.CurrentUser;

public interface ReportService {

	/**
	 * Files a report on an account. It joins the target's open case or opens one (BR-M08-05); one
	 * report per person per open case (BR-M08-47). Up to 3 images of at most 5 MB (JPEG, PNG, WebP) can come along
	 * as evidence (BR-M08-03). Other target kinds are not available yet.
	 */
	ReportReceipt submit(CurrentUser reporter, ReportTargetType targetType, long targetId, ReportReason reason,
		@Nullable String description, List<MultipartFile> evidences);

	default ReportReceipt submit(CurrentUser reporter, ReportTargetType targetType, long targetId, ReportReason reason,
		@Nullable String description) {
		return submit(reporter, targetType, targetId, reason, description, List.of());
	}
}
