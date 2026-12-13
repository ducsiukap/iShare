package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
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

	public PostScanApplyTx(
		PostRepository postRepo,
		GroupPostPolicy groupPolicy,
		MentionService mentionService,
		NotificationService notificationService,
		Clock clock) {
		this(postRepo, groupPolicy, mentionService, notificationService, null, clock);
	}

	@Autowired
	public PostScanApplyTx(
		PostRepository postRepo,
		GroupPostPolicy groupPolicy,
		MentionService mentionService,
		NotificationService notificationService,
		@Nullable AiDecisionLogService aiDecisionLogService,
		Clock clock) {
		this.postRepo = postRepo;
		this.groupPolicy = groupPolicy;
		this.mentionService = mentionService;
		this.notificationService = notificationService;
		this.aiDecisionLogService = aiDecisionLogService;
		this.clock = clock;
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
		Post post = postRepo.findByIdForUpdate(postId).orElse(null);
		if (post == null
			|| post.isPermanentlyDeleted()
			|| post.getPublishState() != PublishState.PENDING
			|| post.isInReviewQueue()
			|| post.isAwaitingGroupReview()
			|| post.getScanVersion() != expectedScanVersion) {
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

		if (result == null || !result.success()) {
			post.markSystemReviewQueue(now);
			postRepo.saveAndFlush(post);
			return;
		}

		double score = result.maxScore();
		if (score >= 0.9) {
			ViolationCategory category = result.category() != null ? result.category() : ViolationCategory.HARASSMENT;
			String reason = result.rawOutput() != null ? result.rawOutput() : "Nội dung vi phạm tiêu chuẩn cộng đồng";
			post.markAiRejected(category, reason, now);
			postRepo.saveAndFlush(post);
			if (author != null && authorId != null) {
				notificationService.postOutcome(NotificationEventType.POST_REJECTED, author, post, now);
				pushAfterCommit(List.of(), authorId);
			}
			return;
		}

		if (score >= 0.5) {
			post.markSystemReviewQueue(now);
			postRepo.saveAndFlush(post);
			return;
		}

		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;
		boolean isAuthorAdmin = author != null && author.getRole() == UserRole.ADMIN;
		if (groupId != null && authorId != null) {
			ComposeGrant grant = groupPolicy.evaluateCompose(authorId, groupId, isAuthorAdmin);
			if (grant.preApprovalOn() && !grant.isOwner()) {
				post.markAwaitingGroupReview(now);
				postRepo.saveAndFlush(post);
				return;
			}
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
