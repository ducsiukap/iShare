package vn.ishare.administration.service.interfaces.report;

import vn.ishare.administration.dto.internal.CaseBanOutcome;
import vn.ishare.administration.dto.internal.CaseWarnOutcome;
import vn.ishare.administration.dto.internal.ConclusionOutcome;
import vn.ishare.administration.enums.BanCommandKind;
import vn.ishare.administration.enums.ReportConclusion;
import vn.ishare.common.security.CurrentUser;

/**
 * Commands on a case the actor holds. Each one locks the case first, checks that the actor may see
 * and hold it, and joins the caller's transaction; the caller owns the commit and every side effect
 * that must wait for it.
 */
public interface CaseResolutionService {

	CaseWarnOutcome warnInCase(CurrentUser actor, long caseId, long userId, String reason);

	CaseBanOutcome banInCase(CurrentUser actor, long caseId, BanCommandKind kind, String reason);

	ConclusionOutcome conclude(CurrentUser actor, long caseId, ReportConclusion conclusion, String reason);
}
