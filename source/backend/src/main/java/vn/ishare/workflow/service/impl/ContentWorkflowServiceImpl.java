package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.notification.dto.MentionNotice;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.service.interfaces.MentionService;
import vn.ishare.post.service.interfaces.MentionService.ContentTarget;
import vn.ishare.post.spi.GroupPostPolicy;
import vn.ishare.post.spi.GroupPostPolicy.ComposeGrant;
import vn.ishare.post.text.PostContentTextExtractor;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.workflow.dto.response.SubmitPostView;
import vn.ishare.workflow.service.interfaces.ContentWorkflowService;

@Service
public class ContentWorkflowServiceImpl implements ContentWorkflowService {

	private static final int MAX_POST_WORDS = 6000;

	private final PostRepository postRepo;
	private final UserRepository userRepo;
	private final GroupPostPolicy groupPolicy;
	private final FeatureSwitchService switches;
	private final MentionService mentionService;
	private final NotificationService notificationService;
	private final Clock clock;

	public ContentWorkflowServiceImpl(
		PostRepository postRepo,
		UserRepository userRepo,
		GroupPostPolicy groupPolicy,
		FeatureSwitchService switches,
		MentionService mentionService,
		NotificationService notificationService,
		Clock clock) {
		this.postRepo = postRepo;
		this.userRepo = userRepo;
		this.groupPolicy = groupPolicy;
		this.switches = switches;
		this.mentionService = mentionService;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Override
	@Transactional
	public SubmitPostView submit(CurrentUser actor, long postId) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		User actorUser = userRepo.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));

		if (post.isPermanentlyDeleted()) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		if (post.getAuthor() == null || !Objects.equals(post.getAuthor().getId(), actor.userId())) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ tác giả mới có quyền gửi bài viết");
		}
		if (post.getPublishState() != PublishState.DRAFT && post.getPublishState() != PublishState.REJECTED) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Chỉ có thể gửi bài viết ở trạng thái nháp hoặc bị từ chối");
		}

		validateForSubmit(post);

		boolean isAdmin = actorUser.getRole() == UserRole.ADMIN;
		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;
		ComposeGrant grant = new ComposeGrant(true, false, false, false);
		if (groupId != null) {
			if (!isAdmin && !switches.isOn(ConfigSwitchName.GROUP_ENABLED)) {
				throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Tính năng nhóm đang tạm khóa");
			}
			grant = groupPolicy.evaluateCompose(actor.userId(), groupId, isAdmin);
			if (!grant.allowed()) {
				throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bạn không có quyền đăng bài trong nhóm này");
			}
		}

		Instant now = clock.instant();
		boolean aiModOn = switches.isOn(ConfigSwitchName.AI_ENABLED)
			&& switches.isOn(ConfigSwitchName.AI_MODERATION);

		String outcome;
		List<MentionNotice> mentionNotices = List.of();
		boolean notifyPublished = false;

		if (isAdmin || !aiModOn) {
			if (groupId != null && grant.preApprovalOn() && !grant.isOwner()) {
				post.markAwaitingGroupReview(now);
				outcome = "QUEUED_GROUP_REVIEW";
			} else {
				post.markPublished(now);
				outcome = "PUBLISHED";
				mentionNotices = mentionService.syncAndNotify(
					ContentTarget.forPost(postId), post.getContent(), true, actor, now);
				notificationService.postOutcome(NotificationEventType.POST_PUBLISHED, actorUser, post, now);
				notifyPublished = true;
			}
		} else {
			post.markPendingScan(now);
			outcome = "PENDING_SCAN";
		}

		Post saved = postRepo.saveAndFlush(post);

		final List<MentionNotice> noticesAfterCommit = mentionNotices;
		final boolean pushSelf = notifyPublished;
		if ((!noticesAfterCommit.isEmpty() || pushSelf) && TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					if (!noticesAfterCommit.isEmpty()) {
						notificationService.pushMentions(noticesAfterCommit);
					}
					if (pushSelf) {
						notificationService.pushPostOutcome(actor.userId());
					}
				}
			});
		}

		return new SubmitPostView(
			saved.getId() != null ? saved.getId() : postId,
			saved.getPublishState(),
			outcome,
			saved.isInReviewQueue(),
			saved.isAwaitingGroupReview(),
			saved.getPublishedAt());
	}

	private static void validateForSubmit(Post post) {
		String title = post.getTitle();
		if (title == null || title.isBlank() || title.strip().length() > 150) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Tiêu đề bài viết phải từ 1 đến 150 ký tự");
		}
		int words = PostContentTextExtractor.countWords(null, post.getContent());
		if (words <= 0) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Nội dung bài viết không được để trống");
		}
		if (words > MAX_POST_WORDS) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Nội dung bài viết tối đa 6.000 từ");
		}
	}
}
