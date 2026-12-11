package vn.ishare.post.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.AuthorView;
import vn.ishare.post.dto.response.PollView;
import vn.ishare.post.dto.response.PostDetailView;
import vn.ishare.post.entity.Poll;
import vn.ishare.post.entity.PollOption;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.PostAttachment;
import vn.ishare.post.repository.PollOptionRepository;
import vn.ishare.post.repository.PollRepository;
import vn.ishare.post.repository.PollSelectionRepository;
import vn.ishare.post.repository.PollSelectionRepository.OptionCount;
import vn.ishare.post.repository.PostAttachmentRepository;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.repository.PostRevisionRepository;
import vn.ishare.post.service.interfaces.PostQueryService;
import vn.ishare.post.spi.GroupPostPolicy;
import vn.ishare.post.spi.PostTaxonomyPort;
import vn.ishare.post.spi.PostTaxonomyPort.TaxonomyView;
import vn.ishare.user.dto.response.UserPresentation;
import vn.ishare.user.dto.response.ViewerContext;
import vn.ishare.user.entity.User;
import vn.ishare.user.service.interfaces.UserPresentationService;
import vn.ishare.user.service.interfaces.UserPresentationService.Surface;
import vn.ishare.user.service.interfaces.ViewerAccessService;

@Service
public class PostQueryServiceImpl implements PostQueryService {

	private static final String ANONYMOUS_LABEL = "Thành viên ẩn danh";

	private final PostRepository postRepo;
	private final PostAttachmentRepository attachmentRepo;
	private final PostRevisionRepository revisionRepo;
	private final PollRepository pollRepo;
	private final PollOptionRepository pollOptionRepo;
	private final PollSelectionRepository pollSelectionRepo;
	private final GroupPostPolicy groupPolicy;
	private final PostTaxonomyPort taxonomyPort;
	private final ViewerAccessService viewerAccessService;
	private final UserPresentationService userPresentationService;
	private final PostReadPolicy readPolicy;
	private final PollViewMapper pollViewMapper;
	private final PostDetailMapper detailMapper;
	private final Clock clock;

	public PostQueryServiceImpl(
		PostRepository postRepo,
		PostAttachmentRepository attachmentRepo,
		PostRevisionRepository revisionRepo,
		PollRepository pollRepo,
		PollOptionRepository pollOptionRepo,
		PollSelectionRepository pollSelectionRepo,
		GroupPostPolicy groupPolicy,
		PostTaxonomyPort taxonomyPort,
		ViewerAccessService viewerAccessService,
		UserPresentationService userPresentationService,
		PostReadPolicy readPolicy,
		PollViewMapper pollViewMapper,
		PostDetailMapper detailMapper,
		Clock clock) {
		this.postRepo = postRepo;
		this.attachmentRepo = attachmentRepo;
		this.revisionRepo = revisionRepo;
		this.pollRepo = pollRepo;
		this.pollOptionRepo = pollOptionRepo;
		this.pollSelectionRepo = pollSelectionRepo;
		this.groupPolicy = groupPolicy;
		this.taxonomyPort = taxonomyPort;
		this.viewerAccessService = viewerAccessService;
		this.userPresentationService = userPresentationService;
		this.readPolicy = readPolicy;
		this.pollViewMapper = pollViewMapper;
		this.detailMapper = detailMapper;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public PostDetailView getDetail(long postId, @Nullable CurrentUser viewer) {
		PostReadSnapshot snapshot = requireNormalRead(postId, viewer);
		Post post = snapshot.post();

		List<PostAttachment> attachments = attachmentRepo.findByPostIdOrderByIdAsc(postId);
		TaxonomyView taxonomy = taxonomyPort.forPost(postId);
		boolean hasRevisions = revisionRepo.existsByPostId(postId);
		PollView pollView = loadPollView(postId, viewer);
		AuthorView authorView = resolveAuthor(post, viewer, snapshot.canRevealAnonymous());

		return detailMapper.map(
			post,
			authorView,
			attachments,
			taxonomy,
			pollView,
			snapshot.isAuthor(),
			hasRevisions);
	}

	@Override
	@Transactional(readOnly = true)
	public PostReadSnapshot requireNormalRead(long postId, @Nullable CurrentUser viewer) {
		Post post = postRepo.findById(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));
		if (post.isPermanentlyDeleted()) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;
		GroupPostPolicy.ReadGrant groupGrant = groupPolicy.evaluateNormalRead(
			viewer != null ? viewer.userId() : null, groupId);
		if (!readPolicy.canNormalRead(post, viewer, groupGrant)) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		boolean isAuthor = readPolicy.isAuthor(post, viewer);
		boolean canReveal = readPolicy.canRevealAnonymous(post, viewer, groupGrant);
		return new PostReadSnapshot(post, isAuthor, canReveal);
	}

	private @Nullable PollView loadPollView(long postId, @Nullable CurrentUser viewer) {
		Optional<Poll> maybePoll = pollRepo.findByPostId(postId);
		if (maybePoll.isEmpty()) {
			return null;
		}
		Poll poll = maybePoll.get();
		long pollId = poll.getId() != null ? poll.getId() : 0L;
		Instant now = clock.instant();
		List<PollOption> options = pollOptionRepo.findByPollIdOrderByIdAsc(pollId);
		List<Long> ownIds = viewer != null
			? pollSelectionRepo.findOwnOptionIds(pollId, viewer.userId())
			: List.of();
		List<OptionCount> counts = pollViewMapper.canViewResults(poll, ownIds, now)
			? pollSelectionRepo.countByOptionForPoll(pollId)
			: List.of();
		return pollViewMapper.map(poll, options, ownIds, counts, now);
	}

	private AuthorView resolveAuthor(Post post, @Nullable CurrentUser viewer, boolean canReveal) {
		if (!canReveal || post.getAuthor() == null || post.getAuthor().getId() == null) {
			return new AuthorView(null, null, ANONYMOUS_LABEL, null, post.isAnonymous());
		}
		User author = post.getAuthor();
		long authorId = author.getId();
		ViewerContext viewerContext = viewerAccessService.resolveViewer(Optional.ofNullable(viewer));
		Map<Long, UserPresentation> presented = userPresentationService.present(
			Set.of(authorId), viewerContext, Surface.POST);
		UserPresentation presentation = presented.get(authorId);
		String displayName = presentation != null
			? presentation.displayName()
			: (author.getDisplayName() != null ? author.getDisplayName() : ANONYMOUS_LABEL);
		String avatarUrl = presentation != null ? presentation.avatarUrl() : null;
		return new AuthorView(
			authorId,
			author.getUsername(),
			displayName,
			avatarUrl,
			post.isAnonymous());
	}
}
