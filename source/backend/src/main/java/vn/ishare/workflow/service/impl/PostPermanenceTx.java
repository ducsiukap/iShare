package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.service.impl.PostLifecycleServiceImpl;
import vn.ishare.post.service.interfaces.PostLifecycleService;

@Component
public class PostPermanenceTx {

	private static final int BATCH_SIZE = 50;

	private final PostLifecycleService lifecycleService;
	private final PostRepository postRepo;
	private final TransactionTemplate txTemplate;
	private final Clock clock;

	public PostPermanenceTx(
		PostLifecycleService lifecycleService,
		PostRepository postRepo,
		PlatformTransactionManager txManager,
		Clock clock) {
		this.lifecycleService = lifecycleService;
		this.postRepo = postRepo;
		this.txTemplate = new TransactionTemplate(txManager);
		this.clock = clock;
	}

	public boolean expireOne(long postId) {
		return Boolean.TRUE.equals(txTemplate.execute(status -> lifecycleService.expireDeletedPost(postId)));
	}

	public int expireDuePostsTick() {
		Instant cutoff = clock.instant().minus(PostLifecycleServiceImpl.RESTORE_WINDOW);
		long cursor = 0L;
		int expiredCount = 0;
		while (true) {
			List<Long> dueIds = postRepo.findExpiredDeletedIds(cutoff, cursor, PageRequest.of(0, BATCH_SIZE));
			if (dueIds.isEmpty()) {
				break;
			}
			for (Long postId : dueIds) {
				cursor = postId;
				if (expireOne(postId)) {
					expiredCount++;
				}
			}
			if (dueIds.size() < BATCH_SIZE) {
				break;
			}
		}
		return expiredCount;
	}
}
