package vn.ishare.workflow.adapter;

import jakarta.persistence.EntityManager;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.spi.NotificationPostPort;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.repository.CommentRepository;
import vn.ishare.post.service.interfaces.PostQueryService;
import vn.ishare.post.service.interfaces.PostReviewService;

/**
 * Layer-8 SPI bridge from NotificationPostPort to implemented post services.
 */
@Component
@Primary
public class NotificationPostPortAdapter implements NotificationPostPort {

	private final PostQueryService postQuery;
	private final PostReviewService postReview;
	private final CommentRepository commentRepository;
	private final EntityManager em;

	public NotificationPostPortAdapter(
		PostQueryService postQuery,
		PostReviewService postReview,
		CommentRepository commentRepository,
		EntityManager em) {
		this.postQuery = Objects.requireNonNull(postQuery);
		this.postReview = Objects.requireNonNull(postReview);
		this.commentRepository = Objects.requireNonNull(commentRepository);
		this.em = Objects.requireNonNull(em);
	}

	@Override
	public PostReference requirePreferenceAccess(@Nullable CurrentUser actor, long postId) {
		PostQueryService.PostReadSnapshot snapshot = postQuery.requireNormalRead(postId, actor);
		Long resolvedId = snapshot.post().getId() != null ? snapshot.post().getId() : postId;
		return new PostReference(resolvedId);
	}

	@Override
	public Optional<Long> resolveParentPostIdForComment(long commentId) {
		return commentRepository.findById(commentId)
			.map(Comment::getPost)
			.map(post -> post.getId());
	}

	@Override
	public boolean canReceivePostContext(long postId, long recipientId) {
		try {
			CurrentUser syntheticViewer = new CurrentUser(recipientId, 1L);
			postQuery.requireNormalRead(postId, syntheticViewer);
			return true;
		} catch (BusinessException ex) {
			return false;
		}
	}

	@Override
	public Optional<ResolvedTarget> resolvePostOrCommentTarget(
		@Nullable CurrentUser actor,
		long postId,
		@Nullable Long commentId,
		@Nullable String reviewContextType,
		@Nullable Long reviewContextId) {
		if ("OWN_HIDDEN_COMMENT".equals(reviewContextType) && actor != null && commentId != null
			&& reviewContextId != null) {
			postReview.getCommentReview(actor, commentId, reviewContextType, reviewContextId);
			return Optional.of(new ResolvedTarget(TargetMode.OWNER_REVIEW,
				"/c/" + commentId + "?contextType=" + reviewContextType + "&contextId=" + reviewContextId));
		}
		try {
			postQuery.requireNormalRead(postId, actor);
			String url = commentId != null ? "/p/" + postId + "#c-" + commentId : "/p/" + postId;
			return Optional.of(new ResolvedTarget(TargetMode.NORMAL, url));
		} catch (BusinessException ex) {
			if (actor != null && reviewContextType != null && reviewContextId != null) {
				try {
					if (commentId != null) {
						postReview.getCommentReview(actor, commentId, reviewContextType, reviewContextId);
						return Optional.of(new ResolvedTarget(
							TargetMode.OWNER_REVIEW,
							"/c/" + commentId + "?contextType=" + reviewContextType + "&contextId=" + reviewContextId
						));
					}
					postReview.getPostReview(actor, postId, reviewContextType, reviewContextId);
					return Optional.of(new ResolvedTarget(
						TargetMode.OWNER_REVIEW,
						"/p/" + postId + "/review?contextType=" + reviewContextType + "&contextId=" + reviewContextId
					));
				} catch (BusinessException ignored) {
					return Optional.empty();
				}
			}
			return Optional.empty();
		}
	}
}
