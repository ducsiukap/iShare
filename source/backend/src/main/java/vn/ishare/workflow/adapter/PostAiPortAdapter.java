package vn.ishare.workflow.adapter;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import vn.ishare.ai.dto.AttemptContext;
import vn.ishare.ai.dto.CallContext;
import vn.ishare.ai.dto.EmbeddingResult;
import vn.ishare.ai.dto.ImageInput;
import vn.ishare.ai.dto.LogicalOutcome;
import vn.ishare.ai.dto.ModerationResult;
import vn.ishare.ai.dto.PollText;
import vn.ishare.ai.dto.ScanInput;
import vn.ishare.ai.dto.SummaryComputation;
import vn.ishare.ai.dto.SummarySnapshot;
import vn.ishare.ai.enums.AiViolationCategory;
import vn.ishare.ai.enums.EmbeddingOutcome;
import vn.ishare.ai.enums.LogicalStatus;
import vn.ishare.ai.enums.ProviderOperation;
import vn.ishare.ai.enums.ScanOutcome;
import vn.ishare.ai.service.interfaces.AiService;
import vn.ishare.ai.service.interfaces.SummaryService;
import vn.ishare.post.enums.ViolationCategory;
import vn.ishare.post.spi.PostAiPort;

/**
 * Layer-8 SPI bridge from PostAiPort to AiService / SummaryService.
 * Keeps vn.ishare.ai (layer 2) completely decoupled from post.spi (layer 4).
 */
@Component
@Primary
public class PostAiPortAdapter implements PostAiPort {

	private final AiService aiService;
	private final SummaryService summaryService;

	public PostAiPortAdapter(AiService aiService, SummaryService summaryService) {
		this.aiService = Objects.requireNonNull(aiService, "aiService must not be null");
		this.summaryService = Objects.requireNonNull(summaryService, "summaryService must not be null");
	}

	@Override
	public PostAiPort.ModerationResult moderate(
		@Nullable String title,
		String plainBody,
		@Nullable Long postId,
		@Nullable Long commentId
	) {
		return moderate(new ScanInput(title, plainBody, null, List.of()));
	}

	@Override
	public PostAiPort.ModerationResult moderatePost(PostModerationInput input) {
		PollText poll = input.pollOptions().isEmpty() ? null
			: new PollText(Objects.toString(input.title(), ""), input.pollOptions());
		return moderate(new ScanInput(input.title(), input.plainBody(), poll,
			input.imageUrls().stream().map(ImageInput::new).toList()));
	}

	private PostAiPort.ModerationResult moderate(ScanInput input) {
		AttemptContext ctx = AttemptContext.callerManaged(
			UUID.randomUUID(),
			ProviderOperation.MODERATION,
			1,
			true,
			0
		);
		vn.ishare.ai.dto.ModerationResult result = aiService.scanAttempt(input, ctx);
		if (result.status() != ScanOutcome.SCORED || result.score() == null) {
			return new PostAiPort.ModerationResult(false, 0.0, null, result.raw());
		}
		return new PostAiPort.ModerationResult(
			true,
			result.score(),
			mapCategory(result.category()),
			result.raw()
		);
	}

	@Override
	public String summarize(@Nullable String title, String plainBody) {
		LogicalOutcome<SummaryComputation> outcome = summaryService.generate(
			new SummarySnapshot(0L, 0L, title, plainBody),
			CallContext.inline(ProviderOperation.SUMMARY, null)
		);
		if (outcome.status() != LogicalStatus.SUCCESS || outcome.value() == null) {
			return "";
		}
		return outcome.value().summaryText();
	}

	@Override
	public float[] embed(@Nullable String title, String plainBody) {
		AttemptContext ctx = AttemptContext.callerManaged(
			UUID.randomUUID(),
			ProviderOperation.POST_EMBEDDING,
			1,
			true,
			0
		);
		EmbeddingResult result = aiService.embedAttempt(title, plainBody, ctx);
		if (result.status() != EmbeddingOutcome.SUCCESS || result.vector() == null) {
			return new float[0];
		}
		return result.vector();
	}

	private static @Nullable ViolationCategory mapCategory(@Nullable AiViolationCategory category) {
		if (category == null) {
			return null;
		}
		return switch (category) {
			case HARASSMENT -> ViolationCategory.HARASSMENT;
			case HATE -> ViolationCategory.HATE;
			case SEXUAL -> ViolationCategory.SEXUAL;
			case VIOLENCE -> ViolationCategory.VIOLENCE;
		};
	}
}
