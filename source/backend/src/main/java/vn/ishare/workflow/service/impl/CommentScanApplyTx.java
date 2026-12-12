package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.ai.dto.AiLogEnvelope;
import vn.ishare.ai.dto.AiSubject;
import vn.ishare.ai.enums.AiCallType;
import vn.ishare.ai.enums.ScoreBand;
import vn.ishare.ai.service.interfaces.AiDecisionLogService;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.enums.CommentModState;
import vn.ishare.post.repository.CommentRepository;
import vn.ishare.post.spi.PostAiPort.ModerationResult;

@Component
public class CommentScanApplyTx {

	private final CommentRepository commentRepo;
	private final @Nullable AiDecisionLogService aiDecisionLogService;
	private final Clock clock;

	public CommentScanApplyTx(CommentRepository commentRepo, Clock clock) {
		this(commentRepo, null, clock);
	}

	@Autowired
	public CommentScanApplyTx(
		CommentRepository commentRepo,
		@Nullable AiDecisionLogService aiDecisionLogService,
		Clock clock) {
		this.commentRepo = commentRepo;
		this.aiDecisionLogService = aiDecisionLogService;
		this.clock = clock;
	}

	@Transactional
	public void apply(
		long commentId,
		@Nullable Instant expectedEditedAt,
		@Nullable ModerationResult result) {
		Comment comment = commentRepo.findByIdForUpdate(commentId).orElse(null);
		if (comment == null
			|| comment.getDeletedAt() != null
			|| comment.getScannedAt() != null
			|| comment.getModState() != CommentModState.NORMAL
			|| !Objects.equals(comment.getEditedAt(), expectedEditedAt)) {
			return;
		}
		Instant now = clock.instant();
		boolean success = result != null && result.success();
		ScoreBand band = success ? scoreBandFor(result.maxScore()) : null;
		if (aiDecisionLogService != null) {
			aiDecisionLogService.record(
				new AiLogEnvelope(
					UUID.randomUUID(),
					AiCallType.MODERATION_SCAN,
					success,
					result != null ? result.rawOutput() : null,
					now,
					band
				),
				AiSubject.forComment(commentId)
			);
		}
		if (!success) {
			return;
		}
		CommentModState target = result.maxScore() >= 0.9
			? CommentModState.HIDDEN
			: CommentModState.NORMAL;
		comment.applyScan(target, now);
		commentRepo.saveAndFlush(comment);
	}

	private static ScoreBand scoreBandFor(double score) {
		if (score >= 0.9) {
			return ScoreBand.HIGH;
		}
		if (score >= 0.5) {
			return ScoreBand.SUSPICIOUS;
		}
		return ScoreBand.CLEAN;
	}
}
