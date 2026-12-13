package vn.ishare.administration.service.interfaces.sanction;

import vn.ishare.administration.dto.internal.BanOutcome;
import vn.ishare.administration.dto.internal.WarnOutcome;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.enums.BanCommandKind;
import vn.ishare.common.security.CurrentUser;

/** Warning and ban rules. Both run inside the caller's transaction, after the case row is locked. */
public interface SanctionService {

	/** Escalates by one level step; at the ceiling it writes nothing and says so. */
	WarnOutcome warn(CurrentUser actor, long userId, String reason, ReportCase reportCase);

	/** 30 days, 90 days, then permanent, or permanent at once (BR-M08-34, BR-M08-35). */
	BanOutcome ban(CurrentUser actor, long userId, ReportCase reportCase, BanCommandKind kind, String reason);
}
