package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.QueueCommandView;
import vn.ishare.group.service.interfaces.GroupQueueService;
import vn.ishare.group.service.interfaces.GroupQueueService.QueueDecisionResult;
import vn.ishare.notification.dto.MentionNotice;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.service.interfaces.MentionService;
import vn.ishare.post.service.interfaces.MentionService.ContentTarget;
import vn.ishare.user.entity.User;

@Component
public class GroupQueueTx {

	private final GroupQueueService queueService;
	private final MentionService mentionService;
	private final NotificationService notificationService;
	private final Clock clock;

	public GroupQueueTx(
		GroupQueueService queueService,
		MentionService mentionService,
		NotificationService notificationService,
		Clock clock) {
		this.queueService = queueService;
		this.mentionService = mentionService;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Transactional
	public TxResult approve(
		@Nullable CurrentUser actor,
		long groupId,
		long postId,
		long reviewVersion,
		long holdVersion) {
		QueueDecisionResult res = queueService.approve(actor, groupId, postId, reviewVersion, holdVersion);
		Post post = res.post();
		User author = post.getAuthor();
		Instant now = clock.instant();
		if (author == null || author.getId() == null) {
			return new TxResult(res.view(), null, List.of());
		}
		long authorId = author.getId();
		List<MentionNotice> mentions = mentionService.syncAndNotify(
			ContentTarget.forPost(postId),
			post.getContent(),
			true,
			new CurrentUser(authorId, 1L),
			now);
		notificationService.postOutcome(NotificationEventType.POST_PUBLISHED, author, post, now);
		return new TxResult(res.view(), authorId, mentions);
	}

	@Transactional
	public TxResult reject(
		@Nullable CurrentUser actor,
		long groupId,
		long postId,
		long reviewVersion,
		long holdVersion,
		String reason) {
		QueueDecisionResult res = queueService.reject(actor, groupId, postId, reviewVersion, holdVersion, reason);
		Post post = res.post();
		User author = post.getAuthor();
		if (author == null || author.getId() == null) {
			return new TxResult(res.view(), null, List.of());
		}
		notificationService.postOutcome(NotificationEventType.POST_REJECTED, author, post, clock.instant());
		return new TxResult(res.view(), author.getId(), List.of());
	}

	public record TxResult(
		QueueCommandView view,
		@Nullable Long authorId,
		List<MentionNotice> mentions
	) {}
}
