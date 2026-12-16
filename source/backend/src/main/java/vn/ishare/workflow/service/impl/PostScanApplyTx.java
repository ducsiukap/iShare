package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ishare.ai.dto.AiLogEnvelope;
import vn.ishare.ai.dto.AiSubject;
import vn.ishare.ai.enums.AiCallType;
import vn.ishare.ai.enums.ScoreBand;
import vn.ishare.ai.service.interfaces.AiDecisionLogService;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.dto.MentionNotice;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.enums.ViolationCategory;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.service.interfaces.MentionService;
import vn.ishare.post.service.interfaces.MentionService.ContentTarget;
import vn.ishare.post.spi.GroupPostPolicy;
import vn.ishare.post.spi.GroupPostPolicy.ComposeGrant;
import vn.ishare.post.spi.PostAiPort.ModerationResult;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.UserRole;

@Component
public class PostScanApplyTx {

	private final PostRepository postRepo;
	private final GroupPostPolicy groupPolicy;
	private final MentionService mentionService;
	private final NotificationService notificationService;
	private final @Nullable AiDecisionLogService aiDecisionLogService;
	private final Clock clock;
	private final @Nullable AiModerationHandoff moderation;

	public PostScanApplyTx(
		PostRepository postRepo,
		GroupPostPolicy groupPolicy,
		MentionService mentionService,
		NotificationService notificationService,
		Clock clock) {
		this(postRepo, groupPolicy, mentionService, notificationService, null, clock, null);
	}

	@Autowired
	public PostScanApplyTx(
		PostRepository postRepo,
		GroupPostPolicy groupPolicy,
		MentionService mentionService,
		NotificationService notificationService,
		@Nullable AiDecisionLogService aiDecisionLogService,
		Clock clock,
		AiModerationHandoff moderation) {
		this.postRepo = postRepo;
		this.groupPolicy = groupPolicy;
		this.mentionService = mentionService;
		this.notificationService = notificationService;
		this.aiDecisionLogService = aiDecisionLogService;
		this.clock = clock;
		this.moderation = moderation;
	}

	@Transactional
	public void apply(long postId, long expectedScanVersion, @Nullable ModerationResult result) {
		apply(postId, expectedScanVersion, result, UUID.randomUUID(), result != null);
	}

	@Transactional
	public void apply(
		long postId,
		long expectedScanVersion,
		@Nullable ModerationResult result,
		UUID logicalCallId,
		boolean aiExecuted) {
		boolean finding = aiExecuted && result != null && result.success() && result.maxScore() >= 0.5
			&& moderation != null;
		Long expectedAuthorId = finding ? postRepo.findAuthorId(postId).orElse(null) : null;
		if (expectedAuthorId != null) moderation.lockAuthor(expectedAuthorId);
		boolean scored = result != null && result.success();
		boolean clean = scored && scoreBandFor(result.maxScore()) == ScoreBand.CLEAN;
		boolean mayEnterGroupQueue = !scored || result.maxScore() < 0.9;
		Long expectedGroupId = mayEnterGroupQueue ? postRepo.findGroupId(postId).orElse(null) : null;
		// Group settings and membership writes take this lock before any post lock.
		boolean groupLocked = expectedGroupId != null && groupPolicy.lockGroupForPostAccess(expectedGroupId);
		Post post = postRepo.findByIdForUpdate(postId).orElse(null);
		if (post == null
			|| post.isPermanentlyDeleted()
			|| post.getPublishState() != PublishState.PENDING
			|| post.isInReviewQueue()
			|| post.isAwaitingGroupReview()
			|| post.getScanVersion() != expectedScanVersion) {
			return;
		}

		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;
		if (mayEnterGroupQueue && !Objects.equals(groupId, expectedGroupId)) {
			return;
		}

		Instant now = clock.instant();
		if (aiExecuted && aiDecisionLogService != null) {
			boolean success = result != null && result.success();
			ScoreBand band = success ? scoreBandFor(result.maxScore()) : null;
			aiDecisionLogService.record(
				new AiLogEnvelope(
					logicalCallId,
					AiCallType.MODERATION_SCAN,
					success,
					result != null ? result.rawOutput() : null,
					now,
					band
				),
				AiSubject.forPost(postId)
			);
		}
		User author = post.getAuthor();
		Long authorId = author != null ? author.getId() : null;
		if (finding && (!Objects.equals(authorId, expectedAuthorId) || !moderation.enabled())) {
			return;
		}

		if (mayEnterGroupQueue && groupId != null) {
			ComposeGrant grant = groupLocked && author != null && authorId != null
				? groupPolicy.evaluateCompose(authorId, groupId, author.getRole() == UserRole.ADMIN)
				: null;
			if (grant == null || !grant.allowed()) {
				post.returnToDraftAfterBlockedSubmission(now);
				postRepo.saveAndFlush(post);
				return;
			}
			if (!grant.isOwner() && (!clean || grant.preApprovalOn())) {
				post.markAwaitingGroupReview(now);
				postRepo.saveAndFlush(post);
				return;
			}
		}

		if (result == null || !result.success()) {
			post.markSystemReviewQueue(now);
			postRepo.saveAndFlush(post);
			return;
		}

		double score = result.maxScore();
		if (score >= 0.9) {
			ViolationCategory category = result.category() != null ? result.category() : ViolationCategory.HARASSMENT;
			String reason = "Nội dung vi phạm tiêu chuẩn cộng đồng";
			post.markAiRejected(category, reason, now);
			postRepo.saveAndFlush(post);
			if (finding && author != null && authorId != null) {
				moderation.record(post, null, author, result, false, NotificationEventType.POST_REJECTED, now);
			} else if (author != null && authorId != null) {
				notificationService.postOutcome(NotificationEventType.POST_REJECTED, author, post, now);
				pushAfterCommit(List.of(), authorId);
			}
			return;
		}

		if (score >= 0.5) {
			post.markSystemReviewQueue(now);
			postRepo.saveAndFlush(post);
			if (finding && author != null && authorId != null) {
				moderation.record(post, null, author, result, true, null, now);
			}
			return;
		}

		post.markPublished(now);
		postRepo.saveAndFlush(post);

		if (author != null && authorId != null) {
			List<MentionNotice> notices = mentionService.syncAndNotify(
				ContentTarget.forPost(postId),
				post.getContent(),
				true,
				new CurrentUser(authorId, 1L),
				now);
			notificationService.postOutcome(NotificationEventType.POST_PUBLISHED, author, post, now);
			pushAfterCommit(notices, authorId);
		}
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

	private void pushAfterCommit(List<MentionNotice> notices, long authorId) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					if (!notices.isEmpty()) {
						notificationService.pushMentions(notices);
					}
					notificationService.pushPostOutcome(authorId);
				}
			});
		}
	}
}
