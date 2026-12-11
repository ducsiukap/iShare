package vn.ishare.post.service.impl;

import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.PostLockView;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.LockLevel;
import vn.ishare.post.enums.LockedBy;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.service.interfaces.PostLockService;
import vn.ishare.user.entity.User;
import vn.ishare.user.repository.UserRepository;

@Service
public class PostLockServiceImpl implements PostLockService {

	private final UserRepository userRepo;
	private final PostRepository postRepo;
	private final PostLockPolicy policy;
	private final Clock clock;

	public PostLockServiceImpl(
		UserRepository userRepo,
		PostRepository postRepo,
		PostLockPolicy policy,
		Clock clock) {
		this.userRepo = userRepo;
		this.postRepo = postRepo;
		this.policy = policy;
		this.clock = clock;
	}

	@Override
	@Transactional
	public PostLockView setLock(CurrentUser actor, long postId, LockLevel targetLevel) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		if (targetLevel == null) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Mức khóa không được trống");
		}

		// Lock order: User -> Post, then read Clock.
		User actorUser = userRepo.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));

		if (post.isPermanentlyDeleted()) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}

		boolean isStaff = policy.isSystemModOrAdmin(actorUser);
		boolean isAuthor = policy.isAuthor(post, actor.userId());

		if (!isStaff && !isAuthor) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bạn không có quyền thay đổi khóa bài viết");
		}
		if (post.getPublishState() == PublishState.DELETED) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Không thể khóa hoặc mở khóa bài viết đã xóa");
		}
		if (post.getPublishState() != PublishState.PUBLISHED && !isAuthor) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}

		if (!isStaff) {
			if (targetLevel == LockLevel.FULLY_LOCKED) {
				throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ điều hành viên mới có thể khóa hoàn toàn bài viết");
			}
			if (post.getLockedBy() == LockedBy.MOD && post.getLockLevel() != LockLevel.NONE) {
				throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Không thể thay đổi khóa do điều hành viên đặt");
			}
		}

		Instant now = clock.instant();
		LockedBy nextLockedBy = policy.resolveNextLockedBy(targetLevel, isStaff);
		post.setLock(targetLevel, nextLockedBy, now);
		postRepo.saveAndFlush(post);

		long id = post.getId() != null ? post.getId() : postId;
		return new PostLockView(
			id,
			post.getLockLevel(),
			post.getLockedBy(),
			policy.allowedActions(post, actorUser, actor.userId()));
	}
}
