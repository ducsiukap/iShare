package vn.ishare.ai.service.interfaces;

import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.ai.dto.AiDecisionView;
import vn.ishare.ai.dto.AiSubject;
import vn.ishare.ai.dto.AttemptContext;
import vn.ishare.ai.dto.CallContext;
import vn.ishare.ai.dto.EmbeddingResult;
import vn.ishare.ai.dto.ModerationResult;
import vn.ishare.ai.dto.ScanInput;
import vn.ishare.ai.dto.TopicSuggestionResult;
import vn.ishare.common.enums.ConfigSwitchName;

/** Public AI module facade for moderation, embeddings, topic suggestions, switch checks, and appeal evidence. */
public interface AiService {

	ModerationResult scan(ScanInput input, AiSubject subject, CallContext context);

	ModerationResult scanAttempt(ScanInput input, AttemptContext context);

	EmbeddingResult embed(@Nullable String title, String plainBody, AiSubject subject, CallContext context);

	EmbeddingResult embedAttempt(@Nullable String title, String plainBody, AttemptContext context);

	EmbeddingResult embedQuery(String normalizedQuery, CallContext context);

	TopicSuggestionResult suggestTopics(
		@Nullable String title,
		String plainBody,
		List<String> catalogNames,
		@Nullable AiSubject subject,
		CallContext context
	);

	boolean isAvailable(ConfigSwitchName feature);

	List<AiDecisionView> decisionsFor(AiSubject subject);
}
