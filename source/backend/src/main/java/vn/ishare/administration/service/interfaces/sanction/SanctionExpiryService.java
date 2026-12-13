package vn.ishare.administration.service.interfaces.sanction;

import java.time.Instant;

/** What the periodic expiry job calls. Each item commits on its own, so one failure never blocks the rest. */
public interface SanctionExpiryService {

	/** Steps down every account whose probation ended (BR-M08-30); returns how many changed. */
	int expireProbations(Instant now);

	/** Ends every temporary ban whose term ran out and returns the account to ACTIVE (BR-M08-37). */
	int expireTemporaryBans(Instant now);
}
