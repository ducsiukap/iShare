package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.dto.MentionNotice;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.service.interfaces.MentionService;
import vn.ishare.post.service.interfaces.MentionService.ContentTarget;
import vn.ishare.post.service.interfaces.PostModerationService;
import vn.ishare.post.service.interfaces.PostModerationService.AppealContext;
import vn.ishare.post.spi.GroupPostPolicy;
import vn.ishare.post.spi.GroupPostPolicy.ComposeGrant;
import vn.ishare.user.entity.User;

/** AUT-M11-004: routes accepted AI-rejection appeals through clean group gate without AI rescan or GROUP_ENABLED check. */
@Service
public class AppealPublishWorkflowImpl {

	private final PostModerationService postModerationService;
	private final GroupPostPolicy groupPolicy;
	private final MentionService mentionService;
	private final NotificationService notificationService;
	private final Clock clock;

	public AppealPublishWorkflowImpl(
		PostModerationService postModerationService,
		GroupPostPolicy groupPolicy,
		MentionService mentionService,
		NotificationService notificationService,
		Clock clock) {
		this.postModerationService = postModerationService;
		this.groupPolicy = groupPolicy;
		this.mentionService = mentionService;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Transactional
	public void applyAcceptedAiAppeal(long postId, Instant expectedRejectedAt) {
		Optional<AppealContext> maybeCtx = postModerationService.prepareAcceptedAiAppeal(postId, expectedRejectedAt);
		if (maybeCtx.isEmpty()) {
			return;
		}
		AppealContext ctx = maybeCtx.get();
		Instant now = clock.instant();

		if (ctx.groupId() != null) {
			ComposeGrant grant = groupPolicy.evaluateCompose(ctx.authorId(), ctx.groupId(), ctx.isAuthorAdmin());
			if (!grant.allowed()) {
				return;
			}
			if (grant.preApprovalOn() && !grant.isOwner()) {
				postModerationService.enqueueFromAppeal(postId, now);
				return;
			}
		}

		Post published = postModerationService.publishFromAppeal(postId, now);
		User author = published.getAuthor();
		if (author != null && author.getId() != null) {
			long authorId = author.getId();
			List<MentionNotice> mentions = mentionService.syncAndNotify(
				ContentTarget.forPost(postId),
				published.getContent(),
				true,
				new CurrentUser(authorId, 1L),
				now);
			notificationService.postOutcome(NotificationEventType.POST_PUBLISHED, author, published, now);
			if (TransactionSynchronizationManager.isSynchronizationActive()) {
				TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
					@Override
					public void afterCommit() {
						if (!mentions.isEmpty()) {
							notificationService.pushMentions(mentions);
						}
						notificationService.pushPostOutcome(authorId);
					}
				});
			}
		}
	}
}
