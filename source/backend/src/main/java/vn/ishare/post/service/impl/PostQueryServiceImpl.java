package vn.ishare.post.service.impl;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.post.repository.CommentRepository;
import vn.ishare.post.repository.UpvoteRepository;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.AuthorView;
import vn.ishare.post.dto.response.PollView;
import vn.ishare.post.dto.response.PostDetailView;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Poll;
import vn.ishare.post.entity.PollOption;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.PostAttachment;
import vn.ishare.post.mapper.PollViewMapper;
import vn.ishare.post.mapper.PostDetailMapper;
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

@Service
public class PostQueryServiceImpl implements PostQueryService {

	private final PostRepository postRepo;
	private final PostAttachmentRepository attachmentRepo;
	private final PostRevisionRepository revisionRepo;
	private final PollRepository pollRepo;
	private final PollOptionRepository pollOptionRepo;
	private final PollSelectionRepository pollSelectionRepo;
	private final GroupPostPolicy groupPolicy;
	private final PostTaxonomyPort taxonomyPort;
	private final PostAuthorPresenter authorPresenter;
	private final PostReadPolicy readPolicy;
	private final PollViewMapper pollViewMapper;
	private final PostDetailMapper detailMapper;
	private final Clock clock;
	private @Nullable UpvoteRepository upvoteRepo;
	private @Nullable CommentRepository commentRepo;

	@Autowired(required = false)
	public void setCountsRepos(
		@Nullable UpvoteRepository upvoteRepo,
		@Nullable CommentRepository commentRepo) {
		this.upvoteRepo = upvoteRepo;
		this.commentRepo = commentRepo;
	}

	public PostQueryServiceImpl(
		PostRepository postRepo,
		PostAttachmentRepository attachmentRepo,
		PostRevisionRepository revisionRepo,
		PollRepository pollRepo,
		PollOptionRepository pollOptionRepo,
		PollSelectionRepository pollSelectionRepo,
		GroupPostPolicy groupPolicy,
		PostTaxonomyPort taxonomyPort,
		PostAuthorPresenter authorPresenter,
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
		this.authorPresenter = authorPresenter;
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
		AuthorView authorView = authorPresenter.present(post, viewer, snapshot.canRevealAnonymous());

		long upvotes = upvoteRepo != null ? upvoteRepo.countForPost(postId) : 0L;
		boolean upvoted = upvoteRepo != null && viewer != null
			&& upvoteRepo.findByUpvoterIdAndPostId(viewer.userId(), postId).isPresent();
		long commentCount = commentRepo != null ? commentRepo.countLiveForPost(postId) : 0L;

		return detailMapper.map(
			post,
			authorView,
			attachments,
			taxonomy,
			pollView,
			snapshot.isAuthor(),
			hasRevisions,
			upvotes,
			upvoted,
			commentCount);
	}

	@Override
	@Transactional(readOnly = true)
	public PostReadSnapshot requireNormalRead(long postId, @Nullable CurrentUser viewer) {
		Post post = postRepo.findById(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));
		return requireNormalRead(post, viewer);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public PostReadSnapshot requireNormalReadForUpdate(long postId, CurrentUser viewer) {
		Long groupId = postRepo.findGroupId(postId).orElse(null);
		if (groupId != null && !groupPolicy.lockGroupForPostAccess(groupId)) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));
		Long currentGroupId = post.getGroup() != null ? post.getGroup().getId() : null;
		if (!Objects.equals(currentGroupId, groupId)) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Ngữ cảnh bài viết đã thay đổi, vui lòng thử lại");
		}
		return requireNormalRead(post, viewer);
	}

	private PostReadSnapshot requireNormalRead(Post post, @Nullable CurrentUser viewer) {
		if (post.isPermanentlyDeleted()) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		authorPresenter.requireLifecycle(post, viewer);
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

	@Override
	@Transactional(readOnly = true)
	public GroupPostPage groupPage(@Nullable CurrentUser viewer, long groupId, @Nullable String cursor, int limit) {
		int bounded = Math.min(Math.max(limit, 1), 50);
		Instant cursorTime = null;
		Long cursorId = null;
		if (cursor != null && !cursor.isBlank()) {
			try {
				String decoded = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
				String[] parts = decoded.split("\\|", 2);
				if (parts.length != 2) {
					throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
				}
				cursorTime = Instant.parse(parts[0]);
				cursorId = Long.parseLong(parts[1]);
			} catch (IllegalArgumentException | java.time.format.DateTimeParseException ex) {
				throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
			}
		}

		GroupPostPolicy.ReadGrant groupGrant = groupPolicy.evaluateNormalRead(
			viewer != null ? viewer.userId() : null, groupId);
		if (!groupGrant.allowed()) {
			return new GroupPostPage(List.of(), null);
		}

		PageRequest pageReq = PageRequest.of(0, bounded + 1);
		List<Post> rows = cursorTime == null
			? postRepo.findGroupPublishedFirstPage(groupId, pageReq)
			: postRepo.findGroupPublishedAfterCursor(groupId, cursorTime, cursorId, pageReq);
		boolean hasMore = rows.size() > bounded;
		List<Post> pageRows = hasMore ? rows.subList(0, bounded) : rows;
		var taxonomyByPost = taxonomyPort.forPosts(
			pageRows.stream().map(post -> post.getId() != null ? post.getId() : 0L).toList());

		List<PostDetailView> views = pageRows.stream().map(post -> {
			long postId = post.getId() != null ? post.getId() : 0L;
			boolean isAuthor = readPolicy.isAuthor(post, viewer);
			boolean canReveal = readPolicy.canRevealAnonymous(post, viewer, groupGrant);
			AuthorView authorView = authorPresenter.present(post, viewer, canReveal);
			List<PostAttachment> attachments = attachmentRepo.findByPostIdOrderByIdAsc(postId);
			TaxonomyView taxonomy = taxonomyByPost.getOrDefault(postId, TaxonomyView.empty());
			boolean hasRevisions = revisionRepo.existsByPostId(postId);
			PollView pollView = loadPollView(postId, viewer);
			long upvotes = upvoteRepo != null ? upvoteRepo.countForPost(postId) : 0L;
			boolean upvoted = upvoteRepo != null && viewer != null
				&& upvoteRepo.findByUpvoterIdAndPostId(viewer.userId(), postId).isPresent();
			long commentCount = commentRepo != null ? commentRepo.countLiveForPost(postId) : 0L;
			return detailMapper.map(
				post, authorView, attachments, taxonomy, pollView,
				isAuthor, hasRevisions, upvotes, upvoted, commentCount);
		}).toList();

		String nextCursor = null;
		if (hasMore && !pageRows.isEmpty()) {
			Post last = pageRows.getLast();
			Instant ts = last.getPublishedAt() != null ? last.getPublishedAt() : last.getCreatedAt();
			String raw = ts.toString() + "|" + last.getId();
			nextCursor = Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
		}
		return new GroupPostPage(views, nextCursor);
	}

	@Override
	@Transactional(readOnly = true)
	public GroupQueueQueryPage groupQueuePage(long groupId, @Nullable String cursor, int limit) {
		int bounded = Math.min(Math.max(limit, 1), 50);
		Instant cursorTime = null;
		Long cursorId = null;
		if (cursor != null && !cursor.isBlank()) {
			try {
				String decoded = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
				String[] parts = decoded.split("\\|", 2);
				if (parts.length != 2) {
					throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
				}
				cursorTime = Instant.parse(parts[0]);
				cursorId = Long.parseLong(parts[1]);
			} catch (IllegalArgumentException | java.time.format.DateTimeParseException ex) {
				throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
			}
		}

		PageRequest pageReq = PageRequest.of(0, bounded + 1);
		List<Post> rows = cursorTime == null
			? postRepo.findGroupQueueFirstPage(groupId, pageReq)
			: postRepo.findGroupQueueAfterCursor(groupId, cursorTime, cursorId, pageReq);
		boolean hasMore = rows.size() > bounded;
		List<Post> pageRows = hasMore ? rows.subList(0, bounded) : rows;
		String nextCursor = null;
		if (hasMore && !pageRows.isEmpty()) {
			Post last = pageRows.getLast();
			String raw = last.getCreatedAt() + "|" + last.getId();
			nextCursor = Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
		}
		return new GroupQueueQueryPage(pageRows, nextCursor);
	}

	@Override
	@Transactional(readOnly = true)
	public ContentRemovalHeader contentRemovalHeader(long groupId, String targetType, long targetId) {
		if ("POST".equalsIgnoreCase(targetType)) {
			Post post = postRepo.findById(targetId)
				.filter(p -> !p.isPermanentlyDeleted()
					&& p.getGroup() != null
					&& Long.valueOf(groupId).equals(p.getGroup().getId()))
				.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết trong nhóm"));
			long authorId = post.getAuthor() != null && post.getAuthor().getId() != null ? post.getAuthor().getId() : 0L;
			return new ContentRemovalHeader(groupId, authorId, targetId, "POST", targetId);
		}
		if ("COMMENT".equalsIgnoreCase(targetType)) {
			if (commentRepo == null) {
				throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bình luận");
			}
			Comment comment = commentRepo.findById(targetId)
				.filter(c -> c.getDeletedAt() == null
					&& c.getPost() != null
					&& c.getPost().getGroup() != null
					&& Long.valueOf(groupId).equals(c.getPost().getGroup().getId()))
				.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bình luận trong nhóm"));
			long authorId = comment.getAuthor() != null && comment.getAuthor().getId() != null ? comment.getAuthor().getId() : 0L;
			long parentPostId = comment.getPost().getId() != null ? comment.getPost().getId() : 0L;
			return new ContentRemovalHeader(groupId, authorId, parentPostId, "COMMENT", targetId);
		}
		throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Loại nội dung không hợp lệ");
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
}
