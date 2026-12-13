package vn.ishare.user.service.interfaces;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.internal.DeactivationContext;
import vn.ishare.user.dto.response.WarningStatusView;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;

public interface AccountService {
	DeactivationContext deactivateSelf(CurrentUser actor);

	/**
	 * Locks the account row and returns its stored warning state. Moderation takes this lock after the case row,
	 * always in that order. Must run inside the moderation transaction.
	 */
	WarningStatusView getWarningStatusForUpdate(long userId);

	/** Writes count and probation end (BR-M08-29, BR-M08-30). Must run inside the moderation transaction. */
	void applyWarningStatus(long userId, int warningCount, @Nullable Instant probationEndsAt);

	/**
	 * BANNED (with the deadline, null for a permanent ban) or back to ACTIVE (lift or expiry). A ban revokes every
	 * session and returns the revoked session ids so the caller can close their streams after commit.
	 */
	List<Long> changeStatus(long userId, AccountStatus status, @Nullable Instant banEndsAt);

	/** Accounts whose probation has ended and still carry warnings; the expiry job steps each one down. */
	List<Long> findUserIdsWithLapsedProbation(Instant now);

	/** Role change by moderation, for example a banned Moderator back to USER (FR-M08-14.05). */
	void changeRole(long userId, UserRole role);
}
