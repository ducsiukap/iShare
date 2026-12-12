package vn.ishare.ai.dto;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.ishare.ai.enums.EmbeddingOutcome;

/** Typed embedding outcome carrying a validated 1536-dim finite float vector on SUCCESS. */
public record EmbeddingResult(
	EmbeddingOutcome status,
	float @Nullable [] vector,
	@Nullable String raw,
	UUID callId
) {

	public EmbeddingResult {
		Objects.requireNonNull(status, "status must not be null");
		Objects.requireNonNull(callId, "callId must not be null");
	}

	public static EmbeddingResult success(float[] vector, @Nullable String raw, UUID callId) {
		return new EmbeddingResult(EmbeddingOutcome.SUCCESS, vector, raw, callId);
	}

	public static EmbeddingResult aiOff(UUID callId) {
		return new EmbeddingResult(EmbeddingOutcome.AI_OFF, null, null, callId);
	}

	public static EmbeddingResult failed(@Nullable String raw, UUID callId) {
		return new EmbeddingResult(EmbeddingOutcome.FAILED, null, raw, callId);
	}

	public static EmbeddingResult invalidOutput(@Nullable String raw, UUID callId) {
		return new EmbeddingResult(EmbeddingOutcome.INVALID_OUTPUT, null, raw, callId);
	}

	public Optional<float[]> asOptional() {
		return status == EmbeddingOutcome.SUCCESS && vector != null
			? Optional.of(vector)
			: Optional.empty();
	}
}
