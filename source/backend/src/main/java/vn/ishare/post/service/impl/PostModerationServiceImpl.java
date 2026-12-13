package vn.ishare.post.service.impl;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.CommentRepository;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.service.interfaces.PostModerationService;
import vn.ishare.user.enums.UserRole;

@Service
public class PostModerationServiceImpl implements PostModerationService {

	public static final Duration HOLD_LEASE_DURATION = Duration.ofMinutes(30);

	private final PostRepository postRepo;
	private final CommentRepository commentRepo;

	public PostModerationServiceImpl(PostRepository postRepo, CommentRepository commentRepo) {
		this.postRepo = postRepo;
		this.commentRepo = commentRepo;
	}

	@Override
	@Transactional
	public Post openGroupQueuePost(
		long groupId,
		long postId,
		long viewerMemberId,
		long expectedReviewVersion,
		Instant now) {
		Post post = lockAwaitingPost(groupId, postId, expectedReviewVersion);
		if (post.getGroupHolder() != null
			&& Long.valueOf(viewerMemberId).equals(post.getGroupHolder().getId())
			&& !isHoldExpired(post, now)) {
			post.touchGroupHold(now);
			postRepo.flush();
		}
		return post;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public Post claimGroupPost(
		long groupId,
		long postId,
		GroupMember claimerMember,
		boolean isGroupMod,
		long expectedReviewVersion,
		Instant now) {
		Post post = lockAwaitingPost(groupId, postId, expectedReviewVersion);
		if (isGroupMod && post.getAuthor() != null && claimerMember.getUser() != null
			&& Objects.equals(post.getAuthor().getId(), claimerMember.getUser().getId())) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Quản trị viên nhóm không thể tự duyệt bài của mình");
		}
		GroupMember currentHolder = post.getGroupHolder();
		if (currentHolder != null) {
			if (!isHoldExpired(post, now)) {
				if (Objects.equals(currentHolder.getId(), claimerMember.getId())) {
					return post;
				}
				throw new BusinessException(CommonErrorCode.CONFLICT, "Bài viết đang được người khác giữ duyệt");
			}
			post.releaseGroupHold();
		}
		post.claimGroupReview(claimerMember, now);
		postRepo.flush();
		return post;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public Post approveGroupPost(
		long groupId,
		long postId,
		long holderMemberId,
		long expectedReviewVersion,
		long expectedHoldVersion,
		Instant now) {
		Post post = lockHeldPostForDecision(groupId, postId, holderMemberId, expectedReviewVersion, expectedHoldVersion, now);
		post.publishFromGroup(now);
		postRepo.flush();
		return post;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public Post rejectGroupPost(
		long groupId,
		long postId,
		long holderMemberId,
		long expectedReviewVersion,
		long expectedHoldVersion,
		String reason,
		Instant now) {
		if (reason == null || reason.isBlank()) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Lý do từ chối không được trống");
		}
		Post post = lockHeldPostForDecision(groupId, postId, holderMemberId, expectedReviewVersion, expectedHoldVersion, now);
		post.rejectFromGroup(reason, now);
		postRepo.flush();
		return post;
	}

	@Override
	@Transactional(readOnly = true)
	public List<Long> findDueGroupHoldIds(Instant cutoff, int limit) {
		return postRepo.findDueGroupHoldIds(cutoff, PageRequest.of(0, Math.max(1, limit)));
	}

	@Override
	@Transactional
	public void expireGroupHold(long postId, Instant now) {
		Post post = postRepo.findByIdForUpdate(postId).orElse(null);
		if (post == null || post.isPermanentlyDeleted()
			|| post.getPublishState() != PublishState.PENDING
			|| !post.isAwaitingGroupReview()
			|| post.getGroupHolder() == null) {
			return;
		}
		if (isHoldExpired(post, now)) {
			post.releaseGroupHold();
			postRepo.flush();
		}
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<AppealContext> prepareAcceptedAiAppeal(long postId, Instant expectedRejectedAt) {
		Post post = postRepo.findById(postId).orElse(null);
		if (post == null
			|| post.isPermanentlyDeleted()
			|| post.getPublishState() != PublishState.REJECTED
			|| post.getViolationCategory() == null
			|| post.getRejectedAt() == null
			|| !post.getRejectedAt().equals(expectedRejectedAt)) {
			return Optional.empty();
		}
		long authorId = post.getAuthor() != null && post.getAuthor().getId() != null ? post.getAuthor().getId() : 0L;
		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;
		boolean isAdmin = post.getAuthor() != null && post.getAuthor().getRole() == UserRole.ADMIN;
		return Optional.of(new AppealContext(post, authorId, groupId, isAdmin));
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public Post enqueueFromAppeal(long postId, Instant now) {
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));
		post.markAwaitingGroupReview(now);
		post.releaseGroupHold();
		postRepo.flush();
		return post;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public Post publishFromAppeal(long postId, Instant now) {
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));
		post.publishFromGroup(now);
		postRepo.flush();
		return post;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public RemovalOutcome removeFromGroup(long groupId, String targetType, long targetId, long parentPostId) {
		Post post = postRepo.findByIdForUpdate(parentPostId)
			.filter(p -> !p.isPermanentlyDeleted()
				&& p.getGroup() != null
				&& Long.valueOf(groupId).equals(p.getGroup().getId()))
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết trong nhóm"));

		if ("POST".equalsIgnoreCase(targetType)) {
			if (post.getPublishState() != PublishState.PUBLISHED) {
				throw new BusinessException(CommonErrorCode.CONFLICT, "Chỉ có thể gỡ bài viết đã đăng");
			}
			boolean changed = post.removeFromGroup();
			postRepo.flush();
			long authorId = post.getAuthor() != null && post.getAuthor().getId() != null ? post.getAuthor().getId() : 0L;
			return new RemovalOutcome(changed, post, authorId);
		}
		if ("COMMENT".equalsIgnoreCase(targetType)) {
			Comment comment = commentRepo.findByIdForUpdate(targetId)
				.filter(c -> c.getDeletedAt() == null
					&& c.getPost() != null
					&& Long.valueOf(parentPostId).equals(c.getPost().getId()))
				.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bình luận trong nhóm"));
			boolean changed = comment.removeFromGroup();
			commentRepo.flush();
			long authorId = comment.getAuthor() != null && comment.getAuthor().getId() != null ? comment.getAuthor().getId() : 0L;
			return new RemovalOutcome(changed, post, authorId);
		}
		throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Loại nội dung không hợp lệ");
	}

	private Post lockAwaitingPost(long groupId, long postId, long expectedReviewVersion) {
		Post post = postRepo.findByIdForUpdate(postId)
			.filter(p -> !p.isPermanentlyDeleted()
				&& p.getGroup() != null
				&& Long.valueOf(groupId).equals(p.getGroup().getId()))
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết trong nhóm"));
		if (post.getPublishState() != PublishState.PENDING || !post.isAwaitingGroupReview()) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Bài viết không còn trong hàng chờ duyệt của nhóm");
		}
		if (post.getGroupReviewVersion() != expectedReviewVersion) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Phiên bản bài viết đã thay đổi, vui lòng tải lại");
		}
		return post;
	}

	private Post lockHeldPostForDecision(
		long groupId,
		long postId,
		long holderMemberId,
		long expectedReviewVersion,
		long expectedHoldVersion,
		Instant now) {
		Post post = lockAwaitingPost(groupId, postId, expectedReviewVersion);
		if (post.getGroupHolder() == null || !Long.valueOf(holderMemberId).equals(post.getGroupHolder().getId())) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Bạn không phải người đang giữ duyệt bài viết này");
		}
		if (isHoldExpired(post, now)) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Phiên giữ duyệt bài viết đã hết hạn");
		}
		if (post.getGroupHoldVersion() != expectedHoldVersion) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Trạng thái giữ duyệt đã thay đổi, vui lòng tải lại");
		}
		return post;
	}

	private static boolean isHoldExpired(Post post, Instant now) {
		if (post.getLastHolderActionAt() == null) {
			return true;
		}
		return !now.isBefore(post.getLastHolderActionAt().plus(HOLD_LEASE_DURATION));
	}
}
