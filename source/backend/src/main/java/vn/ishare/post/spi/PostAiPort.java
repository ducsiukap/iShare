package vn.ishare.post.spi;

import java.util.Optional;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.enums.ViolationCategory;

/** SPI for AI moderation, summarization, and embedding operations owned by ai (TV2). */
public interface PostAiPort {

	ModerationResult moderate(@Nullable String title, String plainBody, @Nullable Long postId, @Nullable Long commentId);

	String summarize(@Nullable String title, String plainBody);

	float[] embed(@Nullable String title, String plainBody);

	record ModerationResult(boolean success, double maxScore, @Nullable ViolationCategory category, @Nullable String rawOutput) {}
}
