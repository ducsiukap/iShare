package vn.ishare.administration.service.interfaces.report;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.dto.response.CaseView;
import vn.ishare.administration.dto.response.CaseRow;
import vn.ishare.administration.dto.response.ClaimResult;
import vn.ishare.administration.enums.ReportTargetType;
import vn.ishare.common.dto.response.PageResponse;
import vn.ishare.common.security.CurrentUser;

/** The staff-side view of reports: the queue, one case, and taking a case. */
public interface ReportQueueService {

	/** Open cases the actor may see, heaviest first (BR-M08-06, BR-M08-07). */
	PageResponse<CaseRow> queue(CurrentUser actor, @Nullable ReportTargetType targetType, int page, int size);

	/** Opening a case you hold restarts its 30-minute window (BR-M08-09). A case you may not see is a 404. */
	CaseView getCase(CurrentUser actor, long caseId);

	/** Idempotent for the current holder; an expired hold can be taken over. */
	ClaimResult claim(CurrentUser actor, long caseId);
}
