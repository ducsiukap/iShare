package vn.ishare.workflow.service.interfaces;

import vn.ishare.administration.dto.response.BanResult;
import vn.ishare.administration.dto.response.ConclusionResult;
import vn.ishare.administration.dto.response.WarningResult;
import vn.ishare.administration.enums.BanCommandKind;
import vn.ishare.administration.enums.ReportConclusion;
import vn.ishare.common.security.CurrentUser;

/**
 * Commands that change several modules at once: the case, the account, the notice and the email
 * commit together; streams and pushes follow the commit.
 */
public interface ModerationWorkflowService {

	/** Throws {@code BAN_REQUIRED} after commit when the user is at the ceiling; the case may then carry a ban request. */
	WarningResult warn(CurrentUser actor, long caseId, long userId, String reason);

	BanResult ban(CurrentUser actor, long caseId, BanCommandKind kind, String reason);

	ConclusionResult conclude(CurrentUser actor, long caseId, ReportConclusion conclusion, String reason);
}
