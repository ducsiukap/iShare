package vn.ishare.post.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.dto.response.PostVisibilityView;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.ModState;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.service.interfaces.PostRescanService;
import vn.ishare.post.service.interfaces.PostVisibilityService;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.repository.UserRepository;

@Service
public class PostVisibilityServiceImpl implements PostVisibilityService {

	private final PostRepository postRepo;
	private final UserRepository userRepo;
	private final PostRescanService rescanService;
	private final FeatureSwitchService switches;
	private final Clock clock;

	public PostVisibilityServiceImpl(
		PostRepository postRepo,
		UserRepository userRepo,
		PostRescanService rescanService,
		FeatureSwitchService switches,
		Clock clock) {
		this.postRepo = postRepo;
		this.userRepo = userRepo;
		this.rescanService = rescanService;
		this.switches = switches;
		this.clock = clock;
	}

	@Override
	@Transactional
	public PostVisibilityView setHidden(CurrentUser actor, long postId, boolean hidden) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		User actorUser = userRepo.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));

		if (post.isPermanentlyDeleted()) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		if (post.getAuthor() == null || !Objects.equals(post.getAuthor().getId(), actor.userId())) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ tác giả mới có quyền ẩn hoặc hiện bài viết");
		}

		Instant now = clock.instant();
		boolean rescanEnqueued = false;

		if (hidden) {
			if (post.getPublishState() == PublishState.PUBLISHED) {
				post.selfHide(now);
			} else if (post.getPublishState() != PublishState.HIDDEN) {
				throw new BusinessException(CommonErrorCode.CONFLICT, "Chỉ có thể ẩn bài viết đang hiển thị");
			}
		} else {
			if (post.getModState() == ModState.HIDDEN) {
				throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bài viết đang bị kiểm duyệt viên ẩn, không thể tự hiện lại");
			}
			if (post.getPublishState() == PublishState.HIDDEN) {
				boolean isAdmin = actorUser.getRole() == UserRole.ADMIN;
				boolean aiModOn = switches.isOn(ConfigSwitchName.AI_ENABLED)
					&& switches.isOn(ConfigSwitchName.AI_MODERATION);
				rescanEnqueued = rescanService.enqueueIfNeeded(post, isAdmin, aiModOn);
				post.unhide(now);
			} else if (post.getPublishState() != PublishState.PUBLISHED) {
				throw new BusinessException(CommonErrorCode.CONFLICT, "Chỉ có thể hiện lại bài viết đang ẩn");
			}
		}

		Post saved = postRepo.saveAndFlush(post);
		return new PostVisibilityView(
			saved.getId() != null ? saved.getId() : postId,
			saved.getPublishState(),
			saved.isEditedWhileHidden(),
			rescanEnqueued);
	}
}
