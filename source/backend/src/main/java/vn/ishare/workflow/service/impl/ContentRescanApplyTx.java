package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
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
	private final Clock clock;

	public ContentRescanApplyTx(
		PostRepository postRepo,
		PostRescanTaskRepository taskRepo,
		Clock clock) {
		this.postRepo = postRepo;
		this.taskRepo = taskRepo;
		this.clock = clock;
	}

	@Transactional
	public @Nullable ClaimedTask claimAndReserveAttempt(long taskId) {
		PostRescanTask task = taskRepo.findById(taskId).orElse(null);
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
		PostRescanTask task = taskRepo.findById(taskId).orElse(null);
		if (task == null || task.getStatus() == TaskStatus.COMPLETED || task.getStatus() == TaskStatus.FAILED) {
			return;
		}
		Instant now = clock.instant();
		if (result == null || !result.success()) {
			if (task.getAttemptCount() >= MAX_ATTEMPTS) {
				task.markFailed();
				taskRepo.saveAndFlush(task);
				log.error("Post rescan failed permanently after {} attempts for postId={} scanVersion={}",
					task.getAttemptCount(), task.getPostId(), task.getScanVersion());
			} else {
				task.scheduleRetry(now.plusSeconds(RETRY_DELAY_SECONDS));
				taskRepo.saveAndFlush(task);
			}
			return;
		}

		Post post = postRepo.findByIdForUpdate(task.getPostId()).orElse(null);
		if (post != null
			&& !post.isPermanentlyDeleted()
			&& post.getPublishState() == PublishState.PUBLISHED
			&& post.getModState() != ModState.HIDDEN
			&& post.getScanVersion() == task.getScanVersion()
			&& result.maxScore() >= 0.5) {
			// Rescan never rejects or hides; it only flags for moderation review and keeps PUBLISHED.
			post.flagAfterRescan();
			postRepo.saveAndFlush(post);
		}
		task.complete();
		taskRepo.saveAndFlush(task);
	}

	public record ClaimedTask(long taskId, long postId, long scanVersion, int attemptCount) {}
}
