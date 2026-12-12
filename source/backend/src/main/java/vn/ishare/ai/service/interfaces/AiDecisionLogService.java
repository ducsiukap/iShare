package vn.ishare.ai.service.interfaces;

import java.util.List;
import vn.ishare.ai.dto.AiDecisionView;
import vn.ishare.ai.dto.AiLogEnvelope;
import vn.ishare.ai.dto.AiSubject;
import vn.ishare.ai.dto.LogReceipt;

/**
 * Immutable AI decision log service for MODERATION_SCAN, POST_EMBEDDING, and TOPIC_SUGGESTION.
 * Reads via decisionsFor() require caller-side appeal/staff authorization before invocation.
 */
public interface AiDecisionLogService {

	LogReceipt record(AiLogEnvelope envelope, AiSubject subject);

	List<AiDecisionView> decisionsFor(AiSubject subject);
}
