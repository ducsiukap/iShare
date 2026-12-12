package vn.ishare.ai.service.interfaces;

import java.util.List;
import vn.ishare.ai.dto.AiDecisionView;
import vn.ishare.ai.dto.AiSubject;
import vn.ishare.ai.dto.AttemptContext;
import vn.ishare.ai.dto.CallContext;
import vn.ishare.ai.dto.ModerationResult;
import vn.ishare.ai.dto.ScanInput;
import vn.ishare.common.enums.ConfigSwitchName;

/** Public AI module facade for content moderation, switch checks, and authorized evidence lookup. */
public interface AiService {

	ModerationResult scan(ScanInput input, AiSubject subject, CallContext context);

	ModerationResult scanAttempt(ScanInput input, AttemptContext context);

	boolean isAvailable(ConfigSwitchName feature);

	List<AiDecisionView> decisionsFor(AiSubject subject);
}
