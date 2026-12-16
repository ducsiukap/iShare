package vn.ishare.post.service.impl;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.config.properties.CloudinaryProperties;
import vn.ishare.post.entity.PollOption;
import vn.ishare.post.entity.PostAttachment;
import vn.ishare.post.enums.AttachmentKind;
import vn.ishare.post.repository.PollOptionRepository;
import vn.ishare.post.repository.PollRepository;
import vn.ishare.post.repository.PostAttachmentRepository;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.spi.PostAiPort.PostModerationInput;
import vn.ishare.post.text.PostContentTextExtractor;
import vn.ishare.user.enums.UserRole;

@Service
public class PostModerationInputReader {
	private final PostRepository posts;
	private final PollRepository polls;
	private final PollOptionRepository options;
	private final PostAttachmentRepository attachments;
	private final CloudinaryProperties cloudinary;

	public PostModerationInputReader(PostRepository posts, PollRepository polls, PollOptionRepository options,
		PostAttachmentRepository attachments, CloudinaryProperties cloudinary) {
		this.posts = posts;
		this.polls = polls;
		this.options = options;
		this.attachments = attachments;
		this.cloudinary = cloudinary;
	}

	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public Optional<PostModerationInput> read(long postId, long expectedScanVersion) {
		return posts.findById(postId)
			.filter(post -> !post.isPermanentlyDeleted() && post.getScanVersion() == expectedScanVersion)
			.filter(post -> post.getAuthor() != null && post.getAuthor().getRole() != UserRole.ADMIN)
			.map(post -> new PostModerationInput(postId, expectedScanVersion, post.getTitle(),
				PostContentTextExtractor.extractPlainText(post.getContent()),
				polls.findByPostId(postId)
					.map(poll -> options.findByPollIdOrderByIdAsc(poll.getId()).stream().map(PollOption::getLabel).toList())
					.orElse(List.of()),
				attachments.findByPostIdOrderByIdAsc(postId).stream()
					.filter(attachment -> attachment.getKind() == AttachmentKind.IMAGE)
					.map(PostAttachment::getFileUrl)
					.filter(this::isTrustedImage)
					.toList()));
	}

	private boolean isTrustedImage(String value) {
		String cloud = cloudinary.cloudName();
		if (cloud == null || cloud.isBlank()) return false;
		try {
			URI uri = URI.create(value);
			return "https".equalsIgnoreCase(uri.getScheme()) && "res.cloudinary.com".equalsIgnoreCase(uri.getHost())
				&& uri.getRawUserInfo() == null && uri.getPort() == -1
				&& uri.normalize().getRawPath().startsWith("/" + cloud + "/image/upload/");
		} catch (IllegalArgumentException invalid) {
			return false;
		}
	}
}
