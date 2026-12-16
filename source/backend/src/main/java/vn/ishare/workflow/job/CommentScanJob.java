package vn.ishare.workflow.job;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.repository.CommentRepository;
import vn.ishare.post.spi.PostAiPort;
import vn.ishare.post.spi.PostAiPort.ModerationResult;
import vn.ishare.post.text.PostContentTextExtractor;
import vn.ishare.workflow.service.impl.CommentScanApplyTx;

@Component
public class CommentScanJob {

	private static final int BATCH_SIZE = 30;
	private final CommentRepository commentRepo;
	private final PostAiPort aiPort;
	private final FeatureSwitchService switches;
	private final CommentScanApplyTx applyTx;
	private final Clock clock;
	private final int minimumReplies;
	private final Duration window;

	public CommentScanJob(
		CommentRepository commentRepo,
		PostAiPort aiPort,
		FeatureSwitchService switches,
		CommentScanApplyTx applyTx,
		Clock clock,
		@Value("${app.ai.comment-scan-min-replies:10}") int minimumReplies,
		@Value("${app.ai.comment-scan-window:5m}") Duration window) {
		this.commentRepo = commentRepo;
		this.aiPort = aiPort;
		this.switches = switches;
		this.applyTx = applyTx;
		this.clock = clock;
		if (minimumReplies < 1 || window.isNegative() || window.isZero()) {
			throw new IllegalArgumentException("Comment scan threshold and window must be positive");
		}
		this.minimumReplies = minimumReplies;
		this.window = window;
	}

	public void runOnce() {
		boolean aiOn = switches.isOn(ConfigSwitchName.AI_ENABLED)
			&& switches.isOn(ConfigSwitchName.AI_MODERATION);
		if (!aiOn) {
			return;
		}
		Instant now = clock.instant();
		List<Comment> candidates = commentRepo.findUnscannedForScan(now.minus(window), now, minimumReplies, PageRequest.of(0, BATCH_SIZE));
		for (Comment comment : candidates) {
			if (comment.getId() == null) continue;
			long commentId = comment.getId();
			Long postId = comment.getPost() != null ? comment.getPost().getId() : null;
			Instant expectedEditedAt = comment.getEditedAt();
			String plain = PostContentTextExtractor.extractPlainText(comment.getContent());
			ModerationResult result = attempt(plain, postId, commentId);
			if (result == null || !result.success()) {
				try {
					Thread.sleep(Duration.ofSeconds(2));
				} catch (InterruptedException interrupted) {
					Thread.currentThread().interrupt();
					return;
				}
				if (!switches.isAiOn(ConfigSwitchName.AI_MODERATION)) return;
				result = attempt(plain, postId, commentId);
			}
			applyTx.apply(commentId, expectedEditedAt, result);
		}
	}

	private @Nullable ModerationResult attempt(
		String plain,
		@Nullable Long postId,
		long commentId) {
		try {
			return aiPort.moderate(null, plain, postId, commentId);
		} catch (RuntimeException ignored) {
			return null;
		}
	}
}
