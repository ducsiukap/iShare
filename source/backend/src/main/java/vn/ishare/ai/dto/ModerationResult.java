package vn.ishare.ai.dto;

import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.ishare.ai.enums.AiViolationCategory;
import vn.ishare.ai.enums.ScanOutcome;
import vn.ishare.ai.enums.ScoreBand;

/** Moderation finding returned to Content/Workflow callers; never carries publish/ban instructions. */
public record ModerationResult(
	ScanOutcome status,
	@Nullable Double score,
	@Nullable AiViolationCategory category,
	@Nullable ScoreBand band,
	@Nullable String raw,
	UUID callId
) {

	public ModerationResult {
		Objects.requireNonNull(status, "status must not be null");
		Objects.requireNonNull(callId, "callId must not be null");
	}

	public static ModerationResult scored(
		double score,
		AiViolationCategory category,
		ScoreBand band,
		@Nullable String raw,
		UUID callId
	) {
		return new ModerationResult(ScanOutcome.SCORED, score, category, band, raw, callId);
	}

	public static ModerationResult aiOff(UUID callId) {
		return new ModerationResult(ScanOutcome.AI_OFF, null, null, null, null, callId);
	}

	public static ModerationResult failed(@Nullable String raw, UUID callId) {
		return new ModerationResult(ScanOutcome.FAILED, null, null, null, raw, callId);
	}

	public static ModerationResult invalidOutput(@Nullable String raw, UUID callId) {
		return new ModerationResult(ScanOutcome.INVALID_OUTPUT, null, null, null, raw, callId);
	}
}
