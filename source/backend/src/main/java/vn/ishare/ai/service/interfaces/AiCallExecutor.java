package vn.ishare.ai.service.interfaces;

import vn.ishare.ai.dto.AttemptContext;
import vn.ishare.ai.dto.AttemptOutcome;
import vn.ishare.ai.dto.CallContext;
import vn.ishare.ai.dto.LogicalOutcome;
import vn.ishare.ai.enums.ProviderOperation;

/** Central AI outbound executor enforcing feature switches, timeouts, and single retry ownership. */
public interface AiCallExecutor {

	LogicalOutcome<String> execute(ProviderOperation operation, Object payload, CallContext context);

	AttemptOutcome<String> attempt(ProviderOperation operation, Object payload, AttemptContext context);
}
