package vn.ishare.post.spi.defaults;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.ishare.post.spi.GroupPostPolicy;
import vn.ishare.post.spi.PostAiPort;
import vn.ishare.post.spi.PostBookmarkCleanupPort;
import vn.ishare.post.spi.PostReviewContextPort;
import vn.ishare.post.spi.PostRewardPort;
import vn.ishare.post.spi.PostTaxonomyPort;

/**
 * Narrow fallback adapters when neighboring owner modules are not yet wired.
 * Non-group operations work normally; group-scoped and review-context operations fail closed.
 */
@Configuration
public class PostDefaultSpiConfiguration {

	@Bean
	@ConditionalOnMissingBean(GroupPostPolicy.class)
	public GroupPostPolicy defaultGroupPostPolicy() {
		return new GroupPostPolicy() {
			@Override
			public ComposeGrant evaluateCompose(long actorId, @Nullable Long groupId, boolean isAdmin) {
				if (groupId == null) {
					return new ComposeGrant(true, false, false, false);
				}
				return new ComposeGrant(false, false, false, false);
			}

			@Override
			public boolean lockGroupForPostAccess(long groupId) {
				return false;
			}

			@Override
			public ReadGrant evaluateNormalRead(@Nullable Long viewerId, @Nullable Long groupId) {
				return groupId == null ? new ReadGrant(true, false) : new ReadGrant(false, false);
			}

			@Override
			public boolean canEditOwnContent(long actorId, @Nullable Long groupId) {
				return groupId == null;
			}

			@Override
			public boolean canInteract(@Nullable Long actorId, @Nullable Long groupId) {
				return groupId == null;
			}
		};
	}

	@Bean
	@ConditionalOnMissingBean(PostTaxonomyPort.class)
	public PostTaxonomyPort defaultPostTaxonomyPort() {
		return postId -> PostTaxonomyPort.TaxonomyView.empty();
	}

	@Bean
	@ConditionalOnMissingBean(PostBookmarkCleanupPort.class)
	public PostBookmarkCleanupPort defaultPostBookmarkCleanupPort() {
		return postId -> 0L;
	}

	@Bean
	@ConditionalOnMissingBean(PostRewardPort.class)
	public PostRewardPort defaultPostRewardPort() {
		return new PostRewardPort() {
			@Override
			public RewardReceipt applyUpvoteDelta(long targetId, boolean isPost, long recipientId, long giverId, boolean added, Instant now) {
				return RewardReceipt.zero();
			}

			@Override
			public int deductForPermanentPost(long postId, long authorId, long effectiveUpvoteCount, Instant now) {
				return 0;
			}

			@Override
			public int deductForDeletedComment(long commentId, long authorId, long effectiveUpvoteCount, Instant now) {
				return 0;
			}
		};
	}

	@Bean
	@ConditionalOnMissingBean(PostReviewContextPort.class)
	public PostReviewContextPort defaultPostReviewContextPort() {
		return new PostReviewContextPort() {
			@Override
			public OptionalGrant authorizePostReview(long actorId, String contextType, long contextId, long postId) {
				return OptionalGrant.denied();
			}

			@Override
			public OptionalGrant authorizeCommentReview(long actorId, String contextType, long contextId, long commentId) {
				return OptionalGrant.denied();
			}
		};
	}

	@Bean
	@ConditionalOnMissingBean(PostAiPort.class)
	public PostAiPort defaultPostAiPort() {
		return new PostAiPort() {
			@Override
			public ModerationResult moderate(@Nullable String title, String plainBody, @Nullable Long postId, @Nullable Long commentId) {
				return new ModerationResult(false, 0.0, null, "AI moderation adapter not wired");
			}

			@Override
			public String summarize(@Nullable String title, String plainBody) {
				return "";
			}

			@Override
			public float[] embed(@Nullable String title, String plainBody) {
				return new float[0];
			}
		};
	}
}
