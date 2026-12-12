package vn.ishare.post.service.impl;

import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.post.entity.EmbeddingTask;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.EmbeddingTaskRepository;
import vn.ishare.post.service.interfaces.PostEmbeddingService;

@Service
public class PostEmbeddingServiceImpl implements PostEmbeddingService {

	private final EmbeddingTaskRepository taskRepo;
	private final Clock clock;

	public PostEmbeddingServiceImpl(EmbeddingTaskRepository taskRepo, Clock clock) {
		this.taskRepo = taskRepo;
		this.clock = clock;
	}

	@Override
	@Transactional
	public void markNeeded(Post post) {
		post.markEmbeddingNeeded();
		Long postId = post.getId();
		if (postId != null
			&& post.getPublishState() == PublishState.PUBLISHED
			&& !post.isPermanentlyDeleted()
			&& taskRepo.findByPostIdAndTextVersion(postId, post.getTextVersion()).isEmpty()) {
			taskRepo.save(new EmbeddingTask(postId, post.getTextVersion(), UUID.randomUUID(), clock.instant()));
		}
	}
}
