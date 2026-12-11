package vn.ishare.post.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.PostLifecycleView;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.ModState;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.repository.UpvoteRepository;
import vn.ishare.post.service.interfaces.PostLifecycleService;
import vn.ishare.post.spi.PostBookmarkCleanupPort;
import vn.ishare.post.spi.PostRewardPort;
import vn.ishare.user.repository.UserRepository;

@Service
public class PostLifecycleServiceImpl implements PostLifecycleService {

	public static final Duration RESTORE_WINDOW = Duration.ofHours(168);

	private final UserRepository userRepo;
	private final PostRepository postRepo;
	private final UpvoteRepository upvoteRepo;
	private final PostRewardPort rewardPort;
	private final PostBookmarkCleanupPort bookmarkCleanupPort;
	private final Clock clock;

	public PostLifecycleServiceImpl(
		UserRepository userRepo,
		PostRepository postRepo,
		UpvoteRepository upvoteRepo,
		PostRewardPort rewardPort,
		PostBookmarkCleanupPort bookmarkCleanupPort,
		Clock clock) {
		this.userRepo = userRepo;
		this.postRepo = postRepo;
		this.upvoteRepo = upvoteRepo;
		this.rewardPort = rewardPort;
		this.bookmarkCleanupPort = bookmarkCleanupPort;
		this.clock = clock;
	}

	@Override
	@Transactional
	public PostLifecycleView softDelete(CurrentUser actor, long postId) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		userRepo.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));

		if (post.isPermanentlyDeleted()) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		if (post.getAuthor() == null || !Objects.equals(post.getAuthor().getId(), actor.userId())) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ tác giả mới có quyền xóa bài viết");
		}

		Instant now = clock.instant();
		post.softDelete(now);
		postRepo.saveAndFlush(post);

		Instant restoreEndsAt = post.getDeletedAt() != null ? post.getDeletedAt().plus(RESTORE_WINDOW) : null;
		return new PostLifecycleView(
			post.getId() != null ? post.getId() : postId,
			post.getPublishState(),
			restoreEndsAt,
			post.isPermanentlyDeleted());
	}

	@Override
	@Transactional
	public PostLifecycleView restore(CurrentUser actor, long postId) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		userRepo.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));

		if (post.isPermanentlyDeleted()) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		if (post.getAuthor() == null || !Objects.equals(post.getAuthor().getId(), actor.userId())) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ tác giả mới có quyền khôi phục bài viết");
		}
		if (post.getPublishState() != PublishState.DELETED) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Bài viết không ở trạng thái đã xóa");
		}
		if (post.getModState() == ModState.HIDDEN) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không thể khôi phục bài viết đang bị ẩn");
		}

		Instant now = clock.instant();
		Instant deletedAt = post.getDeletedAt();
		if (deletedAt == null || !now.isBefore(deletedAt.plus(RESTORE_WINDOW))) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Đã quá thời hạn 168 giờ khôi phục bài viết");
		}

		post.restoreBeforeDeadline(now);
		postRepo.saveAndFlush(post);

		return new PostLifecycleView(
			post.getId() != null ? post.getId() : postId,
			post.getPublishState(),
			null,
			false);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean expireDeletedPost(long postId) {
		Post probe = postRepo.findById(postId).orElse(null);
		if (probe == null || probe.isPermanentlyDeleted() || probe.getAuthor() == null || probe.getAuthor().getId() == null) {
			return false;
		}
		long authorId = probe.getAuthor().getId();

		// Lock order: User (author) -> Post, then recheck cycle with Clock.
		userRepo.findByIdForUpdate(authorId);
		Post post = postRepo.findByIdForUpdate(postId).orElse(null);
		if (post == null || post.isPermanentlyDeleted() || post.getPublishState() != PublishState.DELETED) {
			return false;
		}

		Instant now = clock.instant();
		Instant deletedAt = post.getDeletedAt();
		if (deletedAt == null || now.isBefore(deletedAt.plus(RESTORE_WINDOW))) {
			return false;
		}
		if (!post.markPermanent(now)) {
			return false;
		}

		if (!post.isPointsDeducted()) {
			long effectiveUpvotes = upvoteRepo.countForPost(postId);
			int deducted = rewardPort.deductForPermanentPost(postId, authorId, effectiveUpvotes, now);
			post.recordPointDeduction(deducted);
		}
		bookmarkCleanupPort.deleteForPermanentPost(postId);
		postRepo.saveAndFlush(post);
		return true;
	}
}
