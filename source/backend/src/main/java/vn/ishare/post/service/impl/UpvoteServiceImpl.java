package vn.ishare.post.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.post.dto.response.UpvoteView;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.Upvote;
import vn.ishare.post.entity.UpvoteChange;
import vn.ishare.post.enums.CommentModState;
import vn.ishare.post.enums.LockLevel;
import vn.ishare.post.enums.ModState;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.CommentRepository;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.repository.UpvoteChangeRepository;
import vn.ishare.post.repository.UpvoteRepository;
import vn.ishare.post.service.interfaces.UpvoteService;
import vn.ishare.post.spi.GroupPostPolicy;
import vn.ishare.post.spi.PostRewardPort;
import vn.ishare.post.spi.PostRewardPort.RewardReceipt;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.repository.UserRepository;

@Service
public class UpvoteServiceImpl implements UpvoteService {

	private final UserRepository userRepo;
	private final PostRepository postRepo;
	private final CommentRepository commentRepo;
	private final UpvoteRepository upvoteRepo;
	private final UpvoteChangeRepository changeRepo;
	private final GroupPostPolicy groupPolicy;
	private final PostRewardPort rewardPort;
	private final FeatureSwitchService switches;
	private final NotificationService notificationService;
	private final Clock clock;

	public UpvoteServiceImpl(
		UserRepository userRepo,
		PostRepository postRepo,
		CommentRepository commentRepo,
		UpvoteRepository upvoteRepo,
		UpvoteChangeRepository changeRepo,
		GroupPostPolicy groupPolicy,
		PostRewardPort rewardPort,
		FeatureSwitchService switches,
		NotificationService notificationService,
		Clock clock) {
		this.userRepo = userRepo;
		this.postRepo = postRepo;
		this.commentRepo = commentRepo;
		this.upvoteRepo = upvoteRepo;
		this.changeRepo = changeRepo;
		this.groupPolicy = groupPolicy;
		this.rewardPort = rewardPort;
		this.switches = switches;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Override
	@Transactional
	public UpvoteView setPostUpvote(CurrentUser actor, long postId, boolean active) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		Post probe = postRepo.findById(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));
		Long authorId = probe.getAuthor() != null ? probe.getAuthor().getId() : null;
		if (authorId == null) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		if (Objects.equals(authorId, actor.userId())) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không thể tự upvote bài viết của mình");
		}

		// Lock order: User (min -> max) -> Post
		LockedUsers users = lockUsersAscending(actor.userId(), authorId);
		User giver = users.giver();
		User author = users.author();
		checkGamificationGate(giver);

		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));
		if (post.isPermanentlyDeleted()
			|| post.getPublishState() != PublishState.PUBLISHED
			|| post.getModState() != ModState.NORMAL) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;
		if (!groupPolicy.canInteract(actor.userId(), groupId)) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bạn không có quyền tương tác tại đây");
		}
		if (post.getLockLevel() == LockLevel.FULLY_LOCKED) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Bài viết đã bị khóa hoàn toàn");
		}

		Instant now = clock.instant();
		Optional<Upvote> existing = upvoteRepo.findByUpvoterIdAndPostId(actor.userId(), postId);
		boolean currentlyActive = existing.isPresent();

		if (currentlyActive == active) {
			long count = upvoteRepo.countForPost(postId);
			return new UpvoteView("POST:" + postId, active, count, now);
		}

		if (active) {
			upvoteRepo.saveAndFlush(Upvote.forPost(now, giver, post));
		} else {
			upvoteRepo.delete(existing.orElseThrow());
			upvoteRepo.flush();
		}

		int appliedDelta = 0;
		if (!post.isPointsDeducted()) {
			RewardReceipt receipt = rewardPort.applyUpvoteDelta(postId, true, authorId, actor.userId(), active, now);
			appliedDelta = receipt.appliedDelta();
		}
		changeRepo.saveAndFlush(active
			? UpvoteChange.postAdded(postId, actor.userId(), authorId, now, appliedDelta)
			: UpvoteChange.postWithdrawn(postId, actor.userId(), authorId, now, appliedDelta));

		Optional<Long> notifyRecipient = notificationService.recordUpvoteDelta(
			true, post, null, author, giver, active, now);
		pushAfterCommit(notifyRecipient);

		long count = upvoteRepo.countForPost(postId);
		return new UpvoteView("POST:" + postId, active, count, now);
	}

	@Override
	@Transactional
	public UpvoteView setCommentUpvote(CurrentUser actor, long commentId, boolean active) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		Comment probe = commentRepo.findById(commentId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bình luận"));
		Long authorId = probe.getAuthor() != null ? probe.getAuthor().getId() : null;
		Long postId = probe.getPost() != null ? probe.getPost().getId() : null;
		if (authorId == null || postId == null) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bình luận");
		}
		if (Objects.equals(authorId, actor.userId())) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không thể tự upvote bình luận của mình");
		}

		// Lock order: User (min -> max) -> Post -> Comment
		LockedUsers users = lockUsersAscending(actor.userId(), authorId);
		User giver = users.giver();
		User author = users.author();
		checkGamificationGate(giver);

		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));
		if (post.isPermanentlyDeleted()
			|| post.getPublishState() != PublishState.PUBLISHED
			|| post.getModState() != ModState.NORMAL) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;
		if (!groupPolicy.canInteract(actor.userId(), groupId)) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bạn không có quyền tương tác tại đây");
		}
		if (post.getLockLevel() == LockLevel.FULLY_LOCKED) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Bài viết đã bị khóa hoàn toàn");
		}

		Comment comment = commentRepo.findByIdForUpdate(commentId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bình luận"));
		if (comment.getDeletedAt() != null || comment.getModState() != CommentModState.NORMAL) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bình luận");
		}

		Instant now = clock.instant();
		Optional<Upvote> existing = upvoteRepo.findByUpvoterIdAndCommentId(actor.userId(), commentId);
		boolean currentlyActive = existing.isPresent();

		if (currentlyActive == active) {
			long count = upvoteRepo.countForComment(commentId);
			return new UpvoteView("COMMENT:" + commentId, active, count, now);
		}

		if (active) {
			upvoteRepo.saveAndFlush(Upvote.forComment(now, giver, comment));
		} else {
			upvoteRepo.delete(existing.orElseThrow());
			upvoteRepo.flush();
		}

		int appliedDelta = 0;
		if (!comment.isPointsDeducted()) {
			RewardReceipt receipt = rewardPort.applyUpvoteDelta(commentId, false, authorId, actor.userId(), active, now);
			appliedDelta = receipt.appliedDelta();
		}
		changeRepo.saveAndFlush(active
			? UpvoteChange.commentAdded(commentId, actor.userId(), authorId, now, appliedDelta)
			: UpvoteChange.commentWithdrawn(commentId, actor.userId(), authorId, now, appliedDelta));

		Optional<Long> notifyRecipient = notificationService.recordUpvoteDelta(
			false, post, comment, author, giver, active, now);
		pushAfterCommit(notifyRecipient);

		long count = upvoteRepo.countForComment(commentId);
		return new UpvoteView("COMMENT:" + commentId, active, count, now);
	}

	private LockedUsers lockUsersAscending(long giverId, long authorId) {
		long firstId = Math.min(giverId, authorId);
		long secondId = Math.max(giverId, authorId);
		User first = userRepo.findByIdForUpdate(firstId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy người dùng"));
		User second = firstId == secondId ? first : userRepo.findByIdForUpdate(secondId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy người dùng"));
		User giver = giverId == firstId ? first : second;
		User author = authorId == firstId ? first : second;
		return new LockedUsers(giver, author);
	}

	private void checkGamificationGate(User giver) {
		if (giver.getRole() != UserRole.ADMIN && !switches.isOn(ConfigSwitchName.GAMIFICATION_ENABLED)) {
			throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE, "Hệ thống điểm thưởng đang tạm tắt");
		}
	}

	private void pushAfterCommit(Optional<Long> recipientId) {
		if (recipientId.isPresent() && TransactionSynchronizationManager.isSynchronizationActive()) {
			long id = recipientId.get();
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					notificationService.pushUpvoteNotification(id);
				}
			});
		}
	}

	private record LockedUsers(User giver, User author) {}
}
