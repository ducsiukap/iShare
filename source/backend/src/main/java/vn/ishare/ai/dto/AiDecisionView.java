package vn.ishare.ai.dto;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.ai.enums.AiCallType;
import vn.ishare.ai.enums.ScoreBand;

/** Read-only evidence projection of an AiDecisionLog for authorized appeal workflows. */
public record AiDecisionView(
	Long id,
	AiCallType callType,
	boolean isSuccess,
	@Nullable String rawOutput,
	@Nullable ScoreBand scoreBand,
	Instant createdAt
) {}
