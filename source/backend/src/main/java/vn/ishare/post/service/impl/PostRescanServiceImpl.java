package vn.ishare.post.service.impl;

import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.PostRescanTask;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.PostRescanTaskRepository;
import vn.ishare.post.service.interfaces.PostRescanService;
import vn.ishare.user.enums.UserRole;

@Service
public class PostRescanServiceImpl implements PostRescanService {

	private final PostRescanTaskRepository taskRepo;
	private final Clock clock;
	private final FeatureSwitchService switches;

	public PostRescanServiceImpl(PostRescanTaskRepository taskRepo, Clock clock, FeatureSwitchService switches) {
		this.taskRepo = taskRepo;
		this.clock = clock;
		this.switches = switches;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean enqueueIfNeeded(Post post, boolean isAdmin, boolean aiModOn) {
		if (post.getId() == null || !post.isEditedWhileHidden() || isAdmin || !aiModOn) {
			return false;
		}
		return enqueue(post);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean enqueuePublishedRevision(Post post) {
		if (post.getId() == null || post.getPublishState() != PublishState.PUBLISHED || post.getAuthor() == null
			|| post.getAuthor().getRole() == UserRole.ADMIN || !switches.isAiOn(ConfigSwitchName.AI_MODERATION)) {
			return false;
		}
		return enqueue(post);
	}

	private boolean enqueue(Post post) {
		if (taskRepo.findByPostIdAndScanVersion(post.getId(), post.getScanVersion()).isPresent()) {
			return false;
		}
		taskRepo.saveAndFlush(new PostRescanTask(post.getId(), post.getScanVersion(), clock.instant()));
		return true;
	}
}
