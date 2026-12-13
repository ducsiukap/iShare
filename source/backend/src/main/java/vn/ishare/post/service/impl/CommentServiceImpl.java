package vn.ishare.post.service.impl;

import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import vn.ishare.post.service.interfaces.MentionService;
import vn.ishare.post.service.interfaces.MentionService.ContentTarget;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.AuthorView;
import vn.ishare.post.dto.response.CommentThreadPage;
import vn.ishare.post.dto.response.CommentView;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.CommentModState;
import vn.ishare.post.enums.LockLevel;
import vn.ishare.post.enums.ModState;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.CommentRepository;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.repository.UpvoteRepository;
import vn.ishare.post.repository.UpvoteRepository.CommentCount;
import vn.ishare.post.service.interfaces.CommentService;
import vn.ishare.post.service.interfaces.PostQueryService;
import vn.ishare.post.service.interfaces.PostQueryService.PostReadSnapshot;
import vn.ishare.post.spi.GroupPostPolicy;
import vn.ishare.post.spi.PostRewardPort;
import vn.ishare.post.text.PostContentTextExtractor;
import vn.ishare.post.text.RichTextValidator;
import vn.ishare.user.dto.response.UserPresentation;
import vn.ishare.user.dto.response.ViewerContext;
import vn.ishare.user.entity.User;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.service.interfaces.UserPresentationService;
import vn.ishare.user.service.interfaces.UserPresentationService.Surface;
import vn.ishare.user.service.interfaces.UserRestrictionService;
import vn.ishare.user.service.interfaces.ViewerAccessService;

@Service
public class CommentServiceImpl implements CommentService {

	private static final int DEFAULT_LIMIT = 20;
	private static final int MAX_LIMIT = 50;
	private static final int MAX_WORDS = 1000;
	private static final String ANONYMOUS_LABEL = "Thành viên ẩn danh";

	private final CommentRepository commentRepo;
	private final PostRepository postRepo;
	private final UserRepository userRepo;
	private final UpvoteRepository upvoteRepo;
	private final PostQueryService postQueryService;
	private final GroupPostPolicy groupPolicy;
	private final PostRewardPort rewardPort;
	private final UserRestrictionService userRestrictionService;
	private final ViewerAccessService viewerAccessService;
	private final UserPresentationService userPresentationService;
	private final EntityManager em;
	private final Clock clock;
	private @Nullable MentionService mentionService;

	@Autowired(required = false)
	public void setMentionService(@Nullable MentionService mentionService) {
		this.mentionService = mentionService;
	}

	public CommentServiceImpl(
		CommentRepository commentRepo,
		PostRepository postRepo,
		UserRepository userRepo,
		UpvoteRepository upvoteRepo,
		PostQueryService postQueryService,
		GroupPostPolicy groupPolicy,
		PostRewardPort rewardPort,
		UserRestrictionService userRestrictionService,
		ViewerAccessService viewerAccessService,
		UserPresentationService userPresentationService,
		EntityManager em,
		Clock clock) {
		this.commentRepo = commentRepo;
		this.postRepo = postRepo;
		this.userRepo = userRepo;
		this.upvoteRepo = upvoteRepo;
		this.postQueryService = postQueryService;
		this.groupPolicy = groupPolicy;
		this.rewardPort = rewardPort;
		this.userRestrictionService = userRestrictionService;
		this.viewerAccessService = viewerAccessService;
		this.userPresentationService = userPresentationService;
		this.em = em;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public CommentThreadPage listThreads(
		long postId,
		@Nullable CurrentUser viewer,
		@Nullable String sort,
		@Nullable String cursor,
		@Nullable Integer limit) {
		String normalizedSort = normalizeSort(sort);
		int pageSize = resolveLimit(limit);
		int offset = decodeOffset(cursor);

		PostReadSnapshot snapshot = postQueryService.requireNormalRead(postId, viewer);
		Post post = snapshot.post();

		PageRequest pageable = PageRequest.of(offset / pageSize, pageSize + 1);
		List<Comment> fetched = switch (normalizedSort) {
			case "NEWEST" -> commentRepo.findVisibleRootsNewest(postId, pageable);
			case "OLDEST" -> commentRepo.findVisibleRootsOldest(postId, pageable);
			default -> commentRepo.findVisibleRootsTop(postId, pageable);
		};

		boolean hasMore = fetched.size() > pageSize;
		List<Comment> roots = hasMore ? fetched.subList(0, pageSize) : fetched;
		if (roots.isEmpty()) {
			return new CommentThreadPage(List.of(), null);
		}

		List<Long> rootIds = roots.stream().map(Comment::getId).filter(Objects::nonNull).toList();
		List<Comment> allReplies = commentRepo.findLiveReplies(rootIds);

		Map<Long, List<Comment>> repliesByParent = new LinkedHashMap<>();
		for (Comment reply : allReplies) {
			if (reply.getParentComment() != null && reply.getParentComment().getId() != null) {
				repliesByParent
					.computeIfAbsent(reply.getParentComment().getId(), k -> new ArrayList<>())
					.add(reply);
			}
		}

		List<Comment> allComments = new ArrayList<>(roots.size() + allReplies.size());
		allComments.addAll(roots);
		allComments.addAll(allReplies);

		List<Long> allIds = allComments.stream().map(Comment::getId).filter(Objects::nonNull).toList();
		Map<Long, Long> upvoteCounts = loadUpvoteCounts(allIds);
		Set<Long> upvotedIds = loadUpvotedIds(viewer, allIds);
		Map<Long, AuthorView> authorMap = loadAuthors(post, allComments, viewer, snapshot.canRevealAnonymous());

		List<CommentView> items = new ArrayList<>(roots.size());
		for (Comment root : roots) {
			long rId = root.getId() != null ? root.getId() : 0L;
			List<Comment> childRows = repliesByParent.getOrDefault(rId, List.of());
			List<CommentView> childViews = childRows.stream()
				.map(child -> toView(post, child, List.of(), viewer, authorMap, upvoteCounts, upvotedIds))
				.toList();
			items.add(toView(post, root, childViews, viewer, authorMap, upvoteCounts, upvotedIds));
		}

		String nextCursor = hasMore ? encodeOffset(offset + pageSize) : null;
		return new CommentThreadPage(items, nextCursor);
	}

	@Override
	@Transactional
	public CommentView create(CurrentUser actor, long postId, String content, @Nullable Long replyToCommentId) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		validateCommentContent(content);

		// Lock order: User -> Post, then read Clock.
		User actorUser = userRepo.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));

		if (post.isPermanentlyDeleted()
			|| post.getPublishState() != PublishState.PUBLISHED
			|| post.getModState() != ModState.NORMAL) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;
		GroupPostPolicy.ReadGrant readGrant = groupPolicy.evaluateNormalRead(actor.userId(), groupId);
		if (groupId != null && !readGrant.allowed()) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		if (!groupPolicy.canInteract(actor.userId(), groupId)) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bạn không có quyền bình luận tại đây");
		}
		if (post.getLockLevel() == LockLevel.COMMENT_LOCKED || post.getLockLevel() == LockLevel.FULLY_LOCKED) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bài viết đã bị khóa bình luận");
		}

		Instant now = clock.instant();
		if (userRestrictionService.isOnProbation(actor.userId(), now)) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Tài khoản đang bị hạn chế bình luận");
		}

		Comment parentRoot = null;
		Comment repliedTo = null;
		if (replyToCommentId != null) {
			Comment target = commentRepo.findById(replyToCommentId)
				.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bình luận cần trả lời"));
			if (target.getPost() == null || !Objects.equals(target.getPost().getId(), postId)) {
				throw new BusinessException(CommonErrorCode.NOT_FOUND, "Bình luận không thuộc bài viết này");
			}
			if (target.getDeletedAt() != null || target.getModState() != CommentModState.NORMAL) {
				throw new BusinessException(CommonErrorCode.CONFLICT, "Không thể trả lời bình luận đã bị xóa hoặc ẩn");
			}
			parentRoot = target.getParentComment() != null ? target.getParentComment() : target;
			repliedTo = target;
		}

		Post postRef = em.getReference(Post.class, postId);
		User authorRef = em.getReference(User.class, actor.userId());
		Comment saved = commentRepo.saveAndFlush(
			Comment.create(content, postRef, authorRef, parentRoot, repliedTo, now));
		if (mentionService != null && saved.getId() != null) {
			mentionService.syncAndNotify(
				ContentTarget.forComment(saved.getId()), content, true, actor, now);
		}

		boolean canReveal = !post.isAnonymous()
			|| (post.getAuthor() != null && Objects.equals(post.getAuthor().getId(), actor.userId()))
			|| readGrant.canRevealAnonymous();
		Map<Long, AuthorView> authors = loadAuthors(post, List.of(saved), actor, canReveal);
		return toView(post, saved, List.of(), actor, authors, Map.of(), Set.of());
	}

	@Override
	@Transactional
	public CommentView edit(CurrentUser actor, long commentId, String content) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		validateCommentContent(content);

		userRepo.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
		Comment comment = commentRepo.findByIdForUpdate(commentId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bình luận"));

		if (comment.getAuthor() == null || !Objects.equals(comment.getAuthor().getId(), actor.userId())) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ tác giả mới có quyền sửa bình luận");
		}
		if (comment.getDeletedAt() != null) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Không thể sửa bình luận đã xóa");
		}
		if (comment.getModState() == CommentModState.HIDDEN) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không thể sửa bình luận đã bị ẩn");
		}

		Post post = comment.getPost();
		if (post == null || post.getId() == null) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		Post lockedPost = postRepo.findByIdForUpdate(post.getId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));
		if (lockedPost.isPermanentlyDeleted() || lockedPost.getPublishState() != PublishState.PUBLISHED) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		if (lockedPost.getLockLevel() == LockLevel.COMMENT_LOCKED || lockedPost.getLockLevel() == LockLevel.FULLY_LOCKED) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bài viết đã bị khóa bình luận");
		}

		Instant now = clock.instant();
		comment.editContent(content, now);
		comment = commentRepo.saveAndFlush(comment);
		if (mentionService != null && comment.getId() != null) {
			mentionService.syncAndNotify(
				ContentTarget.forComment(comment.getId()), content, true, actor, now);
		}

		long cId = comment.getId() != null ? comment.getId() : commentId;
		Map<Long, Long> counts = loadUpvoteCounts(List.of(cId));
		Set<Long> upvoted = loadUpvotedIds(actor, List.of(cId));
		Map<Long, AuthorView> authors = loadAuthors(lockedPost, List.of(comment), actor, true);
		return toView(lockedPost, comment, List.of(), actor, authors, counts, upvoted);
	}

	@Override
	@Transactional
	public CommentView softDelete(CurrentUser actor, long commentId) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		userRepo.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
		Comment comment = commentRepo.findByIdForUpdate(commentId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bình luận"));

		if (comment.getAuthor() == null || !Objects.equals(comment.getAuthor().getId(), actor.userId())) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ tác giả mới có quyền xóa bình luận");
		}

		Instant now = clock.instant();
		comment.softDelete(now);
		if (!comment.isPointsDeducted()) {
			long count = upvoteRepo.countForComment(commentId);
			rewardPort.deductForDeletedComment(commentId, actor.userId(), count, now);
			comment.markPointsDeducted();
		}
		comment = commentRepo.saveAndFlush(comment);

		Post post = comment.getPost();
		Map<Long, AuthorView> authors = post != null
			? loadAuthors(post, List.of(comment), actor, true)
			: Map.of();
		return toView(post, comment, List.of(), actor, authors, Map.of(), Set.of());
	}

	private static void validateCommentContent(String content) {
		RichTextValidator.validate(content);
		int words = PostContentTextExtractor.countWords(null, content);
		if (words <= 0) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Nội dung bình luận không được để trống");
		}
		if (words > MAX_WORDS) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Bình luận tối đa 1.000 từ");
		}
	}

	private Map<Long, Long> loadUpvoteCounts(List<Long> commentIds) {
		if (commentIds.isEmpty()) return Map.of();
		Map<Long, Long> map = new HashMap<>();
		for (CommentCount row : upvoteRepo.countForComments(commentIds)) {
			map.put(row.getCommentId(), row.getCount());
		}
		return map;
	}

	private Set<Long> loadUpvotedIds(@Nullable CurrentUser viewer, List<Long> commentIds) {
		if (viewer == null || commentIds.isEmpty()) return Set.of();
		return new HashSet<>(upvoteRepo.findUpvotedCommentIds(viewer.userId(), commentIds));
	}

	private Map<Long, AuthorView> loadAuthors(
		Post post,
		List<Comment> comments,
		@Nullable CurrentUser viewer,
		boolean canRevealPostAnon) {
		Set<Long> userIds = new HashSet<>();
		for (Comment c : comments) {
			if (c.getAuthor() != null && c.getAuthor().getId() != null) {
				userIds.add(c.getAuthor().getId());
			}
		}
		if (userIds.isEmpty()) {
			return Map.of();
		}
		ViewerContext ctx = viewerAccessService.resolveViewer(Optional.ofNullable(viewer));
		Map<Long, UserPresentation> presented = userPresentationService.present(userIds, ctx, Surface.COMMENT);
		Map<Long, AuthorView> result = new HashMap<>();
		Long postAuthorId = post.getAuthor() != null ? post.getAuthor().getId() : null;

		for (Comment c : comments) {
			User author = c.getAuthor();
			if (author == null || author.getId() == null) continue;
			long uid = author.getId();
			if (result.containsKey(uid)) continue;

			boolean isPostAuthor = postAuthorId != null && postAuthorId.equals(uid);
			if (post.isAnonymous() && isPostAuthor && !canRevealPostAnon) {
				result.put(uid, new AuthorView(null, null, ANONYMOUS_LABEL, null, true));
			} else {
				UserPresentation p = presented.get(uid);
				String displayName = p != null ? p.displayName()
					: ANONYMOUS_LABEL;
				String avatarUrl = p != null ? p.avatarUrl() : null;
				result.put(uid, new AuthorView(p != null && p.contentVisible() ? uid : null, p != null && p.contentVisible() ? author.getUsername() : null, displayName, avatarUrl, false));
			}
		}
		return result;
	}

	private CommentView toView(
		@Nullable Post post,
		Comment c,
		List<CommentView> replies,
		@Nullable CurrentUser viewer,
		Map<Long, AuthorView> authorMap,
		Map<Long, Long> upvoteCounts,
		Set<Long> upvotedIds) {
		long id = c.getId() != null ? c.getId() : 0L;
		long postId = post != null && post.getId() != null ? post.getId() : 0L;
		Long parentId = c.getParentComment() != null ? c.getParentComment().getId() : null;
		Long repliedToId = c.getRepliedTo() != null ? c.getRepliedTo().getId() : null;
		String repliedToName = null;
		if (c.getRepliedTo() != null && c.getRepliedTo().getAuthor() != null && c.getRepliedTo().getAuthor().getId() != null) {
			AuthorView repliedAuthor = authorMap.get(c.getRepliedTo().getAuthor().getId());
			repliedToName = repliedAuthor != null ? repliedAuthor.displayName() : c.getRepliedTo().getAuthor().getDisplayName();
		}

		Long authorId = c.getAuthor() != null ? c.getAuthor().getId() : null;
		AuthorView authorView = authorId != null
			? authorMap.getOrDefault(authorId, new AuthorView(null, null, ANONYMOUS_LABEL, null, false))
			: new AuthorView(null, null, ANONYMOUS_LABEL, null, false);
		boolean isPostAuthor = post != null && post.getAuthor() != null
			&& Objects.equals(post.getAuthor().getId(), authorId);
		boolean own = viewer != null && Objects.equals(authorId, viewer.userId());
		boolean deleted = c.getDeletedAt() != null;
		boolean removed = c.getModState() == CommentModState.HIDDEN;
		String visibleContent = (deleted || removed) ? null : c.getContent();

		return new CommentView(
			id,
			postId,
			parentId,
			repliedToId,
			repliedToName,
			visibleContent,
			authorView,
			isPostAuthor,
			own,
			deleted,
			removed,
			c.getEditedAt() != null,
			upvoteCounts.getOrDefault(id, 0L),
			upvotedIds.contains(id),
			c.getPublishedAt(),
			c.getEditedAt(),
			replies);
	}

	private static String normalizeSort(@Nullable String sort) {
		if (sort == null || sort.isBlank()) return "TOP";
		String upper = sort.trim().toUpperCase(java.util.Locale.ROOT);
		return switch (upper) {
			case "TOP", "NEWEST", "OLDEST" -> upper;
			default -> throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Kiểu sắp xếp bình luận không hợp lệ");
		};
	}

	private static int resolveLimit(@Nullable Integer limit) {
		if (limit == null) return DEFAULT_LIMIT;
		if (limit < 1 || limit > MAX_LIMIT) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Giới hạn phân trang phải từ 1 đến 50");
		}
		return limit;
	}

	private static String encodeOffset(int offset) {
		return Base64.getUrlEncoder().withoutPadding()
			.encodeToString(("c1|" + offset).getBytes(StandardCharsets.UTF_8));
	}

	private static int decodeOffset(@Nullable String cursor) {
		if (cursor == null || cursor.isBlank()) return 0;
		try {
			String decoded = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
			String[] parts = decoded.split("\\|", -1);
			if (parts.length != 2 || !"c1".equals(parts[0])) {
				throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
			}
			int offset = Integer.parseInt(parts[1]);
			if (offset < 0) {
				throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
			}
			return offset;
		} catch (IllegalArgumentException ex) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
		}
	}
}
