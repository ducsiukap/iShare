package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.enums.CommentModState;
import vn.ishare.post.repository.CommentRepository;
import vn.ishare.post.spi.PostAiPort.ModerationResult;

@Component
public class CommentScanApplyTx {

	private final CommentRepository commentRepo;
	private final Clock clock;

	public CommentScanApplyTx(CommentRepository commentRepo, Clock clock) {
		this.commentRepo = commentRepo;
		this.clock = clock;
	}

	@Transactional
	public void apply(
		long commentId,
		@Nullable Instant expectedEditedAt,
		@Nullable ModerationResult result) {
		if (result == null || !result.success()) {
			return;
		}
		Comment comment = commentRepo.findByIdForUpdate(commentId).orElse(null);
		if (comment == null
			|| comment.getDeletedAt() != null
			|| comment.getScannedAt() != null
			|| comment.getModState() != CommentModState.NORMAL
			|| !Objects.equals(comment.getEditedAt(), expectedEditedAt)) {
			return;
		}
		Instant now = clock.instant();
		CommentModState target = result.maxScore() >= 0.9
			? CommentModState.HIDDEN
			: CommentModState.NORMAL;
		comment.applyScan(target, now);
		commentRepo.saveAndFlush(comment);
	}
}
