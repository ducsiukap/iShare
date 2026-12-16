package vn.ishare.workflow.service.impl;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.ai.dto.AiLogEnvelope;
import vn.ishare.ai.dto.AiSubject;
import vn.ishare.ai.enums.AiCallType;
import vn.ishare.ai.enums.ScoreBand;
import vn.ishare.ai.service.interfaces.AiDecisionLogService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.PostRescanTask;
import vn.ishare.post.entity.PostRescanTask.TaskStatus;
import vn.ishare.post.enums.ModState;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.repository.PostRescanTaskRepository;
import vn.ishare.post.spi.PostAiPort.ModerationResult;

@Component
public class ContentRescanApplyTx {

	private static final Logger log = LoggerFactory.getLogger(ContentRescanApplyTx.class);
	private static final int MAX_ATTEMPTS = 3;
	private static final long LEASE_SECONDS = 60L;
	private static final long RETRY_DELAY_SECONDS = 30L;

	private final PostRepository postRepo;
	private final PostRescanTaskRepository taskRepo;
	private final @Nullable AiDecisionLogService aiDecisionLogService;
	private final Clock clock;
	private final @Nullable AiModerationHandoff moderation;

	public ContentRescanApplyTx(
		PostRepository postRepo,
		PostRescanTaskRepository taskRepo,
		Clock clock) {
		this(postRepo, taskRepo, null, clock, null);
	}

	@Autowired
	public ContentRescanApplyTx(
		PostRepository postRepo,
		PostRescanTaskRepository taskRepo,
		@Nullable AiDecisionLogService aiDecisionLogService,
		Clock clock,
		AiModerationHandoff moderation) {
		this.postRepo = postRepo;
		this.taskRepo = taskRepo;
		this.aiDecisionLogService = aiDecisionLogService;
		this.clock = clock;
		this.moderation = moderation;
	}

	@Transactional
	public @Nullable ClaimedTask claimAndReserveAttempt(long taskId) {
		PostRescanTask task = taskRepo.findByIdForUpdate(taskId).orElse(null);
		if (task == null || task.getStatus() == TaskStatus.COMPLETED || task.getStatus() == TaskStatus.FAILED) {
			return null;
		}
		Instant now = clock.instant();
		if (task.getStatus() == TaskStatus.CLAIMED && task.getLeaseUntil() != null && task.getLeaseUntil().isAfter(now)) {
			return null;
		}
		if (task.getAttemptCount() >= MAX_ATTEMPTS) {
			task.markFailed();
			taskRepo.saveAndFlush(task);
			log.error("Post rescan exhausted {} attempts for postId={} scanVersion={}",
				MAX_ATTEMPTS, task.getPostId(), task.getScanVersion());
			return null;
		}
		String token = UUID.randomUUID().toString();
		task.claim(token, now.plusSeconds(LEASE_SECONDS));
		taskRepo.saveAndFlush(task);
		return new ClaimedTask(taskId, task.getPostId(), task.getScanVersion(), task.getAttemptCount());
	}

	@Transactional
	public void applyResult(long taskId, @Nullable ModerationResult result) {
		applyResult(taskId, result, true);
	}

	@Transactional
	public void applyResult(long taskId, @Nullable ModerationResult result, boolean aiExecuted) {
		applyResult(taskId, null, result, aiExecuted);
	}

	@Transactional
	public void applyResult(ClaimedTask claim, @Nullable ModerationResult result, boolean aiExecuted) {
		applyResult(claim.taskId(), claim.attemptCount(), result, aiExecuted);
	}

	private void applyResult(long taskId, @Nullable Integer attemptCount, @Nullable ModerationResult result, boolean aiExecuted) {
		PostRescanTask task = taskRepo.findByIdForUpdate(taskId).orElse(null);
		if (task == null || task.getStatus() == TaskStatus.COMPLETED || task.getStatus() == TaskStatus.FAILED) {
			return;
		}
		if (attemptCount != null && (task.getStatus() != TaskStatus.CLAIMED || task.getAttemptCount() != attemptCount)) return;
		Instant now = clock.instant();
		UUID logicalCallId = UUID.nameUUIDFromBytes(
			("rescan:" + task.getId() + ":" + task.getScanVersion()).getBytes(StandardCharsets.UTF_8)
		);
		if (result == null || !result.success()) {
			if (task.getAttemptCount() >= MAX_ATTEMPTS) {
				task.markFailed();
				taskRepo.saveAndFlush(task);
				if (aiExecuted && aiDecisionLogService != null) {
					aiDecisionLogService.record(
						new AiLogEnvelope(
							logicalCallId,
							AiCallType.MODERATION_SCAN,
							false,
							result != null ? result.rawOutput() : null,
							now,
							null
						),
						AiSubject.forPost(task.getPostId())
					);
				}
				log.error("Post rescan failed permanently after {} attempts for postId={} scanVersion={}",
					task.getAttemptCount(), task.getPostId(), task.getScanVersion());
			} else {
				task.scheduleRetry(now.plusSeconds(RETRY_DELAY_SECONDS));
				taskRepo.saveAndFlush(task);
			}
			return;
		}

		if (aiExecuted && aiDecisionLogService != null) {
			aiDecisionLogService.record(
				new AiLogEnvelope(
					logicalCallId,
					AiCallType.MODERATION_SCAN,
					true,
					result.rawOutput(),
					now,
					scoreBandFor(result.maxScore())
				),
				AiSubject.forPost(task.getPostId())
			);
		}

		boolean finding = aiExecuted && result.maxScore() >= 0.5 && moderation != null;
		Long expectedAuthorId = finding ? postRepo.findAuthorId(task.getPostId()).orElse(null) : null;
		if (expectedAuthorId != null) moderation.lockAuthor(expectedAuthorId);
		Post post = postRepo.findByIdForUpdate(task.getPostId()).orElse(null);
		if (post != null
			&& !post.isPermanentlyDeleted()
			&& post.getPublishState() == PublishState.PUBLISHED
			&& post.getModState() != ModState.HIDDEN
			&& post.getScanVersion() == task.getScanVersion()
			&& result.maxScore() >= 0.5
			&& (!finding || moderation.enabled() && post.getAuthor() != null
				&& Objects.equals(post.getAuthor().getId(), expectedAuthorId))) {
			// Rescan never rejects or hides; it only flags for moderation review and keeps PUBLISHED.
			post.flagAfterRescan();
			postRepo.saveAndFlush(post);
			if (finding) moderation.record(post, null, post.getAuthor(), result, true, null, now);
		}
		task.complete();
		taskRepo.saveAndFlush(task);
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

	public record ClaimedTask(long taskId, long postId, long scanVersion, int attemptCount) {}
}
