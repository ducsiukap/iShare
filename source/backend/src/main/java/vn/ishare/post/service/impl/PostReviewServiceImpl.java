package vn.ishare.post.service.impl;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.AttachmentView;
import vn.ishare.post.dto.response.AuthorView;
import vn.ishare.post.dto.response.CommentReviewView;
import vn.ishare.post.dto.response.PollView;
import vn.ishare.post.dto.response.PostReviewView;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Poll;
import vn.ishare.post.entity.PollOption;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.PostAttachment;
import vn.ishare.post.mapper.PollViewMapper;
import vn.ishare.post.repository.CommentRepository;
import vn.ishare.post.repository.PollOptionRepository;
import vn.ishare.post.repository.PollRepository;
import vn.ishare.post.repository.PollSelectionRepository;
import vn.ishare.post.repository.PollSelectionRepository.OptionCount;
import vn.ishare.post.repository.PostAttachmentRepository;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.service.interfaces.PostReviewService;
import vn.ishare.post.spi.PostReviewContextPort;
import vn.ishare.post.spi.PostReviewContextPort.OptionalGrant;
import vn.ishare.post.spi.PostTaxonomyPort;
import vn.ishare.post.spi.PostTaxonomyPort.TaxonomyView;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;

@Service
public class PostReviewServiceImpl implements PostReviewService {

	private static final String DELETED_USER_LABEL = "Người dùng đã xóa";
	private static final String DEACTIVATED_USER_LABEL = "Tài khoản tạm ngưng";
	private static final String ANONYMOUS_LABEL = "Thành viên ẩn danh";

	private final PostRepository postRepo;
	private final CommentRepository commentRepo;
	private final PostAttachmentRepository attachmentRepo;
	private final PollRepository pollRepo;
	private final PollOptionRepository pollOptionRepo;
	private final PollSelectionRepository pollSelectionRepo;
	private final PostTaxonomyPort taxonomyPort;
	private final PostReviewContextPort reviewContextPort;
	private final PostAuthorPresenter authorPresenter;
	private final PollViewMapper pollViewMapper;
	private final Clock clock;

	public PostReviewServiceImpl(
		PostRepository postRepo,
		CommentRepository commentRepo,
		PostAttachmentRepository attachmentRepo,
		PollRepository pollRepo,
		PollOptionRepository pollOptionRepo,
		PollSelectionRepository pollSelectionRepo,
		PostTaxonomyPort taxonomyPort,
		PostReviewContextPort reviewContextPort,
		PostAuthorPresenter authorPresenter,
		PollViewMapper pollViewMapper,
		Clock clock) {
		this.postRepo = postRepo;
		this.commentRepo = commentRepo;
		this.attachmentRepo = attachmentRepo;
		this.pollRepo = pollRepo;
		this.pollOptionRepo = pollOptionRepo;
		this.pollSelectionRepo = pollSelectionRepo;
		this.taxonomyPort = taxonomyPort;
		this.reviewContextPort = reviewContextPort;
		this.authorPresenter = authorPresenter;
		this.pollViewMapper = pollViewMapper;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public PostReviewView getPostReview(
		@Nullable CurrentUser actor,
		long postId,
		String contextType,
		long contextId) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		OptionalGrant grant = reviewContextPort.authorizePostReview(actor.userId(), contextType, contextId, postId);
		if (!grant.allowed()) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
		}
		Post post = postRepo.findById(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));

		AuthorView authorView = presentAuthor(post, post.getAuthor(), post.isAnonymous(), actor, grant);
		List<PostAttachment> attachments = attachmentRepo.findByPostIdOrderByIdAsc(postId);
		List<AttachmentView> attachmentViews = attachments.stream()
			.map(att -> new AttachmentView(
				att.getId() != null ? att.getId() : 0L,
				att.getKind(),
				att.getFileFormat(),
				att.getFileSize(),
				att.getFileUrl(),
				att.getFileName()))
			.toList();
		TaxonomyView taxonomy = taxonomyPort.forPost(postId);
		PollView pollView = loadPollView(postId, actor.userId());
		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;

		return new PostReviewView(
			postId,
			post.getTitle(),
			post.getContent(),
			post.getGradeLevel(),
			post.isAnonymous(),
			groupId,
			post.getPublishState(),
			post.getModState(),
			post.getLockLevel(),
			post.isPermanentlyDeleted(),
			true,
			authorView,
			attachmentViews,
			taxonomy.topics(),
			taxonomy.tags(),
			pollView,
			post.getCreatedAt(),
			post.getUpdatedAt(),
			post.getPublishedAt());
	}

	@Override
	@Transactional(readOnly = true)
	public CommentReviewView getCommentReview(
		@Nullable CurrentUser actor,
		long commentId,
		String contextType,
		long contextId) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		OptionalGrant grant = reviewContextPort.authorizeCommentReview(actor.userId(), contextType, contextId, commentId);
		if (!grant.allowed()) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
		}
		Comment comment = commentRepo.findById(commentId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
		Post post = comment.getPost();
		long postId = post != null && post.getId() != null ? post.getId() : 0L;
		Long parentId = comment.getParentComment() != null ? comment.getParentComment().getId() : null;

		AuthorView authorView = presentAuthor(post, comment.getAuthor(), false, actor, grant);
		return new CommentReviewView(
			commentId,
			postId,
			parentId,
			comment.getContent(),
			comment.getDeletedAt() != null,
			comment.isRemovedFromGroup(),
			comment.getModState(),
			true,
			authorView,
			comment.getPublishedAt(),
			comment.getEditedAt());
	}

	private AuthorView presentAuthor(
		@Nullable Post post,
		@Nullable User author,
		boolean isAnonymous,
		CurrentUser actor,
		OptionalGrant grant) {
		if (author == null || author.getStatus() == AccountStatus.DELETED) {
			return new AuthorView(null, null, DELETED_USER_LABEL, null, isAnonymous);
		}
		if (author.getStatus() == AccountStatus.DEACTIVATED) {
			if (grant.canRevealDeactivatedAuthor()) {
				String display = author.getDisplayName() != null ? author.getDisplayName() : author.getUsername();
				return new AuthorView(author.getId(), author.getUsername(), display, null, isAnonymous);
			}
			return new AuthorView(null, null, DEACTIVATED_USER_LABEL, null, isAnonymous);
		}
		boolean isSelf = author.getId() != null && author.getId().equals(actor.userId());
		if (isAnonymous && !isSelf && !grant.canRevealDeactivatedAuthor()) {
			return new AuthorView(null, null, ANONYMOUS_LABEL, null, true);
		}
		if (post != null && post.getAuthor() != null && post.getAuthor().getId() != null
			&& post.getAuthor().getId().equals(author.getId())) {
			return authorPresenter.present(post, actor, true);
		}
		String display = author.getDisplayName() != null ? author.getDisplayName() : author.getUsername();
		return new AuthorView(author.getId(), author.getUsername(), display, null, isAnonymous);
	}

	private @Nullable PollView loadPollView(long postId, long actorId) {
		Optional<Poll> maybePoll = pollRepo.findByPostId(postId);
		if (maybePoll.isEmpty()) {
			return null;
		}
		Poll poll = maybePoll.get();
		long pollId = poll.getId() != null ? poll.getId() : 0L;
		var now = clock.instant();
		List<PollOption> options = pollOptionRepo.findByPollIdOrderByIdAsc(pollId);
		List<Long> ownIds = pollSelectionRepo.findOwnOptionIds(pollId, actorId);
		List<OptionCount> counts = pollViewMapper.canViewResults(poll, ownIds, now)
			? pollSelectionRepo.countByOptionForPoll(pollId)
			: List.of();
		return pollViewMapper.map(poll, options, ownIds, counts, now);
	}
}
