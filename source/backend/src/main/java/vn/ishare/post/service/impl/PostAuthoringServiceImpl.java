package vn.ishare.post.service.impl;

import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.post.service.interfaces.MentionService;
import vn.ishare.post.service.interfaces.PostEmbeddingService;
import vn.ishare.post.service.interfaces.MentionService.ContentTarget;
import vn.ishare.ai.repository.PostSummaryRepository;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.entity.Group;
import vn.ishare.post.dto.request.CreateDraftRequest;
import vn.ishare.post.dto.request.PollDraftInput;
import vn.ishare.post.dto.request.UpdatePostRequest;
import vn.ishare.post.dto.response.PostDraftView;
import vn.ishare.post.dto.response.UploadView;
import vn.ishare.post.entity.Poll;
import vn.ishare.post.entity.PollOption;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.PostAttachment;
import vn.ishare.post.entity.PostRevision;
import vn.ishare.post.enums.LockLevel;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.repository.PollOptionRepository;
import vn.ishare.post.repository.PollRepository;
import vn.ishare.post.repository.PostAttachmentRepository;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.repository.PostRevisionRepository;
import vn.ishare.post.service.interfaces.PostAttachmentService;
import vn.ishare.post.service.interfaces.PostAuthoringService;
import vn.ishare.post.service.interfaces.PostRescanService;
import vn.ishare.post.spi.GroupPostPolicy;
import vn.ishare.post.text.PostContentTextExtractor;
import vn.ishare.post.text.RichTextValidator;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.repository.UserRepository;

@Service
public class PostAuthoringServiceImpl implements PostAuthoringService {

	private static final int MIN_POLL_OPTIONS = 2;
	private static final int MAX_POLL_OPTIONS = 10;

	private final PostRepository postRepo;
	private final PostRevisionRepository revisionRepo;
	private final PollRepository pollRepo;
	private final PollOptionRepository pollOptionRepo;
	private final PostAttachmentRepository attachmentRepo;
	private final PostAttachmentService attachmentService;
	private final UserRepository userRepo;
	private final GroupPostPolicy groupPolicy;
	private final EntityManager em;
	private final Clock clock;
	private @Nullable MentionService mentionService;
	private @Nullable PostSummaryRepository summaryRepo;
	private @Nullable PostEmbeddingService embeddingService;
	private @Nullable PostRescanService rescans;

	@Autowired
	public void setRescans(PostRescanService rescans) {
		this.rescans = rescans;
	}

	@Autowired(required = false)
	public void setMentionService(@Nullable MentionService mentionService) {
		this.mentionService = mentionService;
	}

	@Autowired(required = false)
	public void setSummaryRepository(@Nullable PostSummaryRepository summaryRepo) {
		this.summaryRepo = summaryRepo;
	}

	@Autowired(required = false)
	public void setEmbeddingService(@Nullable PostEmbeddingService embeddingService) {
		this.embeddingService = embeddingService;
	}

	public PostAuthoringServiceImpl(
		PostRepository postRepo,
		PostRevisionRepository revisionRepo,
		PollRepository pollRepo,
		PollOptionRepository pollOptionRepo,
		PostAttachmentRepository attachmentRepo,
		PostAttachmentService attachmentService,
		UserRepository userRepo,
		GroupPostPolicy groupPolicy,
		EntityManager em,
		Clock clock) {
		this.postRepo = postRepo;
		this.revisionRepo = revisionRepo;
		this.pollRepo = pollRepo;
		this.pollOptionRepo = pollOptionRepo;
		this.attachmentRepo = attachmentRepo;
		this.attachmentService = attachmentService;
		this.userRepo = userRepo;
		this.groupPolicy = groupPolicy;
		this.em = em;
		this.clock = clock;
	}

	@Override
	@Transactional
	public PostDraftView createDraft(CurrentUser actor, CreateDraftRequest request) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		Objects.requireNonNull(request, "Yêu cầu không được trống");
		User actorUser = userRepo.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));

		boolean isAdmin = actorUser.getRole() == UserRole.ADMIN;
		GroupPostPolicy.ComposeGrant grant = groupPolicy.evaluateCompose(actor.userId(), request.groupId(), isAdmin);
		if (!grant.allowed()) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bạn không có quyền tạo bài viết tại đây");
		}
		if (request.isAnonymous()) {
			if (request.groupId() == null) {
				throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Không thể đăng ẩn danh ngoài nhóm");
			}
			if (!grant.anonymousAllowed()) {
				throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Nhóm không cho phép đăng bài ẩn danh");
			}
		}

		validateOptionalContent(request.content());
		Instant now = clock.instant();
		if (request.poll() != null) {
			validatePollInput(request.poll(), now);
		}

		User authorRef = em.getReference(User.class, actor.userId());
		Group groupRef = request.groupId() != null ? em.getReference(Group.class, request.groupId()) : null;
		Post post = Post.createDraft(
			normalizeTitle(request.title()),
			request.content(),
			request.gradeLevel(),
			request.isAnonymous(),
			authorRef,
			groupRef,
			now);
		post = postRepo.saveAndFlush(post);

		if (request.poll() != null) {
			createPoll(post, request.poll());
		}

		List<Long> tempIds = request.attachmentTempIds() != null ? request.attachmentTempIds() : List.of();
		List<PostAttachment> attachments = attachmentService.claimForPost(actor.userId(), post, tempIds);
		if (mentionService != null && post.getId() != null) {
			mentionService.syncAndNotify(ContentTarget.forPost(post.getId()), post.getContent(), false, actor, now);
		}
		return toView(post, attachments);
	}

	@Override
	@Transactional
	public PostDraftView update(CurrentUser actor, long postId, UpdatePostRequest request) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		Objects.requireNonNull(request, "Yêu cầu không được trống");

		userRepo.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));

		if (post.isPermanentlyDeleted()) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		if (post.getAuthor() == null || !Objects.equals(post.getAuthor().getId(), actor.userId())) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ tác giả mới có quyền chỉnh sửa bài viết");
		}
		if (post.getPublishState() == PublishState.DELETED) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Không thể chỉnh sửa bài viết đã xóa");
		}
		if (post.getLockLevel() == LockLevel.FULLY_LOCKED) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bài viết đã bị khóa hoàn toàn");
		}

		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;
		if (request.isAnonymous() && groupId == null) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Không thể đăng ẩn danh ngoài nhóm");
		}

		validateOptionalContent(request.content());
		Instant now = clock.instant();
		String nextTitle = normalizeTitle(request.title());
		List<Long> tempIds = request.attachmentTempIds() != null ? request.attachmentTempIds() : List.of();
		boolean scanInputChanged = false;

		if (post.getPublishState() == PublishState.DRAFT) {
			if (request.poll() != null) {
				validatePollInput(request.poll(), now);
				if (pollRepo.findByPostId(postId).isEmpty()) {
					createPoll(post, request.poll());
				}
			}
			post.updateDraft(nextTitle, request.content(), request.gradeLevel(), request.isAnonymous(), now);
		} else {
			if (request.poll() != null) {
				throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Không thể sửa cấu hình bình chọn trong phần sửa bài");
			}
			String oldPlain = PostContentTextExtractor.extractPlainText(post.getContent());
			String newPlain = PostContentTextExtractor.extractPlainText(request.content());
			boolean textChanged = !Objects.equals(post.getTitle(), nextTitle)
				|| !Objects.equals(oldPlain, newPlain);
			scanInputChanged = textChanged
				|| !Objects.equals(post.getContent(), request.content())
				|| !tempIds.isEmpty();

			String oldTitle = Objects.requireNonNullElse(post.getTitle(), "");
			String oldContent = Objects.requireNonNullElse(post.getContent(), "");
			revisionRepo.save(new PostRevision(oldContent, oldTitle, now, post));

			post.applySubmittedEdit(
				nextTitle,
				request.content(),
				request.gradeLevel(),
				textChanged,
				scanInputChanged,
				now);
			if (textChanged && post.getId() != null && summaryRepo != null) {
				summaryRepo.deleteByPostId(post.getId());
			}
			if (textChanged && post.getPublishState() == PublishState.PUBLISHED) {
				if (embeddingService != null) {
					embeddingService.markNeeded(post);
				} else {
					post.markEmbeddingNeeded();
				}
			}
		}

		Post saved = postRepo.saveAndFlush(post);
		if (saved != null) {
			post = saved;
		}
		if (!tempIds.isEmpty()) {
			attachmentService.claimForPost(actor.userId(), post, tempIds);
		}
		if (scanInputChanged && rescans != null) {
			rescans.enqueuePublishedRevision(post);
		}
		List<PostAttachment> attachments = post.getId() != null
			? attachmentRepo.findByPostIdOrderByIdAsc(post.getId())
			: List.of();
		if (mentionService != null && post.getId() != null) {
			boolean publiclyVisible = post.getPublishState() == PublishState.PUBLISHED
				&& post.getModState() == vn.ishare.post.enums.ModState.NORMAL;
			mentionService.syncAndNotify(
				ContentTarget.forPost(post.getId()), post.getContent(), publiclyVisible, actor, now);
		}
		return toView(post, attachments);
	}

	private void createPoll(Post post, PollDraftInput input) {
		Poll poll = pollRepo.saveAndFlush(new Poll(
			input.allowMultiple(),
			input.showResultBeforeVote(),
			input.expiresAt(),
			false,
			post));
		List<PollOption> options = new ArrayList<>(input.options().size());
		for (String label : input.options()) {
			options.add(new PollOption(label.strip(), poll));
		}
		pollOptionRepo.saveAll(options);
	}

	private static void validateOptionalContent(@Nullable String content) {
		if (content != null && !content.isBlank()) {
			RichTextValidator.validate(content);
		}
	}

	private static void validatePollInput(PollDraftInput input, Instant now) {
		if (input.options() == null
			|| input.options().size() < MIN_POLL_OPTIONS
			|| input.options().size() > MAX_POLL_OPTIONS) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Bình chọn phải có từ 2 đến 10 lựa chọn");
		}
		for (String option : input.options()) {
			if (option == null || option.isBlank()) {
				throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Lựa chọn bình chọn không được để trống");
			}
		}
		if (input.expiresAt() == null || !input.expiresAt().isAfter(now)) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Thời hạn bình chọn phải sau thời điểm hiện tại");
		}
	}

	private static @Nullable String normalizeTitle(@Nullable String title) {
		return title == null ? null : title.strip();
	}

	private static PostDraftView toView(Post post, List<PostAttachment> attachments) {
		long id = post.getId() != null ? post.getId() : 0L;
		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;
		List<UploadView> attachmentViews = attachments.stream()
			.map(att -> new UploadView(
				att.getId() != null ? att.getId() : 0L,
				att.getKind(),
				att.getFileFormat(),
				att.getFileSize(),
				att.getFileUrl(),
				att.getFileName()))
			.toList();
		return new PostDraftView(
			id,
			post.getTitle(),
			post.getContent(),
			post.getGradeLevel(),
			post.isAnonymous(),
			groupId,
			post.getPublishState(),
			post.getModState(),
			post.getLockLevel(),
			post.getTextVersion(),
			post.getScanVersion(),
			post.isEditedWhileHidden(),
			attachmentViews,
			post.getUpdatedAt());
	}
}
