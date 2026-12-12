package vn.ishare.post.service.impl;

import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.PostRescanTask;
import vn.ishare.post.repository.PostRescanTaskRepository;
import vn.ishare.post.service.interfaces.PostRescanService;

@Service
public class PostRescanServiceImpl implements PostRescanService {

	private final PostRescanTaskRepository taskRepo;
	private final Clock clock;

	public PostRescanServiceImpl(PostRescanTaskRepository taskRepo, Clock clock) {
		this.taskRepo = taskRepo;
		this.clock = clock;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean enqueueIfNeeded(Post post, boolean isAdmin, boolean aiModOn) {
		if (post.getId() == null || !post.isEditedWhileHidden() || isAdmin || !aiModOn) {
			return false;
		}
		if (taskRepo.findByPostIdAndScanVersion(post.getId(), post.getScanVersion()).isPresent()) {
			return false;
		}
		taskRepo.saveAndFlush(new PostRescanTask(post.getId(), post.getScanVersion(), clock.instant()));
		return true;
	}
}
