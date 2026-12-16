package vn.ishare.post.spi;

import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.enums.ViolationCategory;

/** SPI for AI moderation, summarization, and embedding operations owned by ai (TV2). */
public interface PostAiPort {

	ModerationResult moderate(@Nullable String title, String plainBody, @Nullable Long postId, @Nullable Long commentId);

	default ModerationResult moderatePost(PostModerationInput input) {
		return moderate(input.title(), input.plainBody(), input.postId(), null);
	}

	String summarize(@Nullable String title, String plainBody);

	float[] embed(@Nullable String title, String plainBody);

	record PostModerationInput(long postId, long scanVersion, @Nullable String title, String plainBody,
		List<String> pollOptions, List<String> imageUrls) {
		public PostModerationInput {
			pollOptions = List.copyOf(pollOptions);
			imageUrls = List.copyOf(imageUrls);
		}
	}

	record ModerationResult(boolean success, double maxScore, @Nullable ViolationCategory category, @Nullable String rawOutput) {}
}
