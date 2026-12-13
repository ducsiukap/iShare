package vn.ishare.group.service.interfaces;

import java.time.Instant;
import java.util.List;
import vn.ishare.group.dto.internal.SuccessionOutcome;

public interface OwnerSuccessionService {

	List<Long> planOwnerUnavailable(long userId);

	SuccessionOutcome applyOwnerUnavailable(long userId, Instant now);
}
