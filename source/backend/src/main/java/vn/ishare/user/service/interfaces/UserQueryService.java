package vn.ishare.user.service.interfaces;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import vn.ishare.user.dto.response.UserSummary;
import vn.ishare.user.dto.response.WarningStatusView;

/** Read-only facts about accounts for other modules. Callers decide who may see what. */
public interface UserQueryService {

	Optional<UserSummary> findSummary(long userId);

	Map<Long, UserSummary> findSummaries(Collection<Long> userIds);

	/** Stored state; an account without a row is clean. */
	WarningStatusView getWarningStatus(long userId);
}
