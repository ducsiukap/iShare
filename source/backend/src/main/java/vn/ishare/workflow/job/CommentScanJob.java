package vn.ishare.workflow.job;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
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
	private static final long AI_TIMEOUT_SECONDS = 5L;

	private final CommentRepository commentRepo;
	private final PostAiPort aiPort;
	private final FeatureSwitchService switches;
	private final CommentScanApplyTx applyTx;

	public CommentScanJob(
		CommentRepository commentRepo,
		PostAiPort aiPort,
		FeatureSwitchService switches,
		CommentScanApplyTx applyTx) {
		this.commentRepo = commentRepo;
		this.aiPort = aiPort;
		this.switches = switches;
		this.applyTx = applyTx;
	}

	public void runOnce() {
		boolean aiOn = switches.isOn(ConfigSwitchName.AI_ENABLED)
			&& switches.isOn(ConfigSwitchName.AI_MODERATION);
		if (!aiOn) {
			return;
		}
		List<Comment> candidates = commentRepo.findUnscannedForScan(PageRequest.of(0, BATCH_SIZE));
		for (Comment comment : candidates) {
			if (comment.getId() == null) continue;
			long commentId = comment.getId();
			Long postId = comment.getPost() != null ? comment.getPost().getId() : null;
			Instant expectedEditedAt = comment.getEditedAt();
			String plain = PostContentTextExtractor.extractPlainText(comment.getContent());
			ModerationResult result = callWithTimeout(plain, postId, commentId);
			applyTx.apply(commentId, expectedEditedAt, result);
		}
	}

	private @Nullable ModerationResult callWithTimeout(
		String plain,
		@Nullable Long postId,
		long commentId) {
		try {
			return CompletableFuture.supplyAsync(() -> aiPort.moderate(null, plain, postId, commentId))
				.get(AI_TIMEOUT_SECONDS, TimeUnit.SECONDS);
		} catch (Exception ignored) {
			return null;
		}
	}
}
