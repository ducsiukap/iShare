package vn.ishare.ai.dto;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.ishare.ai.enums.AiCallType;
import vn.ishare.ai.enums.ScoreBand;

/** Immutable payload passed to AiDecisionLogService.record after a logical call finishes. */
public record AiLogEnvelope(
	UUID logicalCallId,
	AiCallType callType,
	boolean isSuccess,
	@Nullable String rawOutput,
	Instant createdAt,
	@Nullable ScoreBand scoreBand
) {

	public AiLogEnvelope {
		Objects.requireNonNull(logicalCallId, "logicalCallId must not be null");
		Objects.requireNonNull(callType, "callType must not be null");
		Objects.requireNonNull(createdAt, "createdAt must not be null");
		if (callType == AiCallType.MODERATION_SCAN && isSuccess && scoreBand == null) {
			throw new IllegalArgumentException("Successful MODERATION_SCAN requires a ScoreBand");
		}
		if ((callType != AiCallType.MODERATION_SCAN || !isSuccess) && scoreBand != null) {
			throw new IllegalArgumentException("scoreBand is only valid for successful MODERATION_SCAN");
		}
	}
}
