package vn.ishare.post.mapper;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.post.dto.response.AttachmentView;
import vn.ishare.post.dto.response.AuthorView;
import vn.ishare.post.dto.response.PollView;
import vn.ishare.post.dto.response.PostDetailView;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.PostAttachment;
import vn.ishare.post.spi.PostTaxonomyPort.TaxonomyView;
import vn.ishare.post.text.PostContentTextExtractor;

@Component
public class PostDetailMapper {

	public PostDetailView map(
		Post post,
		AuthorView author,
		List<PostAttachment> attachments,
		TaxonomyView taxonomy,
		@Nullable PollView poll,
		boolean isAuthor,
		boolean hasRevisions) {
		return map(post, author, attachments, taxonomy, poll, isAuthor, hasRevisions, 0L, false, 0L);
	}

	public PostDetailView map(
		Post post,
		AuthorView author,
		List<PostAttachment> attachments,
		TaxonomyView taxonomy,
		@Nullable PollView poll,
		boolean isAuthor,
		boolean hasRevisions,
		long upvotes,
		boolean upvoted,
		long commentCount) {
		long postId = post.getId() != null ? post.getId() : 0L;
		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;
		List<AttachmentView> attachmentViews = attachments.stream()
			.map(att -> new AttachmentView(
				att.getId() != null ? att.getId() : 0L,
				att.getKind(),
				att.getFileFormat(),
				att.getFileSize(),
				att.getFileUrl(),
				att.getFileName()))
			.toList();
		return new PostDetailView(
			postId,
			post.getTitle(),
			post.getContent(),
			post.getGradeLevel(),
			post.isAnonymous(),
			groupId,
			post.getPublishState(),
			post.getModState(),
			post.getLockLevel(),
			isAuthor,
			isAuthor && post.isInReviewQueue(),
			isAuthor && post.isAwaitingGroupReview(),
			hasRevisions,
			PostContentTextExtractor.countWords(post.getTitle(), post.getContent()),
			post.getTextVersion(),
			upvotes,
			upvoted,
			commentCount,
			author,
			attachmentViews,
			taxonomy.topics(),
			taxonomy.tags(),
			poll,
			post.getCreatedAt(),
			post.getUpdatedAt(),
			post.getPublishedAt());
	}
}
