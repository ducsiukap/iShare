package vn.ishare.workflow.adapter;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import vn.ishare.interaction.repository.InteractionErasureRepository;
import vn.ishare.post.spi.PostBookmarkCleanupPort;

@Component
@Primary
public class PostBookmarkCleanupPortAdapter implements PostBookmarkCleanupPort {

	private final InteractionErasureRepository interactionRepo;

	public PostBookmarkCleanupPortAdapter(InteractionErasureRepository interactionRepo) {
		this.interactionRepo = interactionRepo;
	}

	@Override
	public long deleteForPermanentPost(long postId) {
		return interactionRepo.eraseBookmarksByPostId(postId);
	}
}
