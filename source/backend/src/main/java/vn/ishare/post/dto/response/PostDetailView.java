package vn.ishare.post.dto.response;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.enums.LockLevel;
import vn.ishare.post.enums.ModState;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.spi.PostTaxonomyPort;
import vn.ishare.user.enums.GradeLevel;

public record PostDetailView(
	long id,
	@Nullable String title,
	@Nullable String content,
	@Nullable GradeLevel gradeLevel,
	boolean isAnonymous,
	@Nullable Long groupId,
	PublishState publishState,
	ModState modState,
	LockLevel lockLevel,
	boolean isAuthor,
	boolean isInReviewQueue,
	boolean isAwaitingGroupReview,
	boolean hasRevisions,
	int wordCount,
	long textVersion,
	long upvotes,
	boolean upvoted,
	long commentCount,
	AuthorView author,
	List<AttachmentView> attachments,
	List<PostTaxonomyPort.TopicRef> topics,
	List<PostTaxonomyPort.TagRef> tags,
	@Nullable PollView poll,
	Instant createdAt,
	Instant updatedAt,
	@Nullable Instant publishedAt
) {}
