package vn.ishare.post.service.impl;

import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.CommentModState;
import vn.ishare.post.enums.ModState;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.enums.ViolationCategory;
import vn.ishare.post.repository.CommentRepository;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.spi.GroupPostPolicy;
import vn.ishare.user.enums.UserRole;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class AiContentReviewService {
	private final PostRepository posts;
	private final CommentRepository comments;
	private final GroupPostPolicy groupPolicy;

	public AiContentReviewService(PostRepository posts, CommentRepository comments, GroupPostPolicy groupPolicy) {
		this.posts = posts;
		this.comments = comments;
		this.groupPolicy = groupPolicy;
	}

	public ReviewTarget lock(@Nullable Long postId, @Nullable Long commentId) {
		if (commentId != null) {
			return new ReviewTarget(null, comments.findByIdForUpdate(commentId).orElseThrow(AiContentReviewService::missing));
		}
		if (postId == null) throw missing();
		Long groupId = posts.findGroupId(postId).orElse(null);
		if (groupId != null && !groupPolicy.lockGroupForPostAccess(groupId)) throw missing();
		Post post = posts.findByIdForUpdate(postId).orElseThrow(AiContentReviewService::missing);
		Long currentGroup = post.getGroup() == null ? null : post.getGroup().getId();
		if (!Objects.equals(groupId, currentGroup)) throw new BusinessException(CommonErrorCode.CONFLICT);
		return new ReviewTarget(post, null);
	}

	public void resolve(ReviewTarget target, double score, boolean violation, ViolationCategory category,
		String reason, Instant now) {
		Comment comment = target.comment();
		if (comment != null) {
			if (score < 0.9 && comment.getDeletedAt() == null && comment.getModState() == CommentModState.HIDDEN
				&& !violation) {
				comment.applyScan(CommentModState.NORMAL, now);
			}
			return;
		}
		Post post = target.post();
		if (post == null || post.isPermanentlyDeleted()) return;
		if (post.getModState() == ModState.FLAGGED) {
			post.resolveAiFlag(violation, now);
		} else if (post.getPublishState() == PublishState.PENDING && post.isInReviewQueue()) {
			resolvePending(post, violation, category, reason, now);
		}
	}

	private void resolvePending(Post post, boolean violation, ViolationCategory category, String reason, Instant now) {
		if (violation) {
			post.markAiRejected(category, reason, now);
			return;
		}
		if (post.getGroup() == null) {
			post.markPublished(now);
			return;
		}
		var author = post.getAuthor();
		var grant = author == null ? null : groupPolicy.evaluateCompose(
			author.getId(), post.getGroup().getId(), author.getRole() == UserRole.ADMIN);
		if (grant == null || !grant.allowed()) {
			post.returnToDraftAfterBlockedSubmission(now);
		} else if (grant.preApprovalOn() && !grant.isOwner()) {
			post.markAwaitingGroupReview(now);
		} else {
			post.markPublished(now);
		}
	}

	private static BusinessException missing() {
		return new BusinessException(CommonErrorCode.NOT_FOUND);
	}

	public record ReviewTarget(@Nullable Post post, @Nullable Comment comment) {}
}
