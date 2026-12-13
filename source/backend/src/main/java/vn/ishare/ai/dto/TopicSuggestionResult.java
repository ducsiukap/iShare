package vn.ishare.ai.dto;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.ishare.ai.enums.SuggestionOutcome;

/** Raw topic names returned by AI before authoritative catalog filtering in the Topic module. */
public record TopicSuggestionResult(
	SuggestionOutcome status,
	List<String> rawNames,
	@Nullable String rawOutput,
	UUID callId
) {

	public TopicSuggestionResult {
		Objects.requireNonNull(status, "status must not be null");
		Objects.requireNonNull(callId, "callId must not be null");
		rawNames = rawNames == null ? List.of() : List.copyOf(rawNames);
	}

	public static TopicSuggestionResult success(List<String> rawNames, @Nullable String rawOutput, UUID callId) {
		return new TopicSuggestionResult(SuggestionOutcome.SUCCESS, rawNames, rawOutput, callId);
	}

	public static TopicSuggestionResult aiOff(UUID callId) {
		return new TopicSuggestionResult(SuggestionOutcome.AI_OFF, List.of(), null, callId);
	}

	public static TopicSuggestionResult failed(@Nullable String rawOutput, UUID callId) {
		return new TopicSuggestionResult(SuggestionOutcome.FAILED, List.of(), rawOutput, callId);
	}

	public static TopicSuggestionResult invalidOutput(@Nullable String rawOutput, UUID callId) {
		return new TopicSuggestionResult(SuggestionOutcome.INVALID_OUTPUT, List.of(), rawOutput, callId);
	}
}
