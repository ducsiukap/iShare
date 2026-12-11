package vn.ishare.post.service.impl;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.FileStorage;
import vn.ishare.common.storage.StoredFile;
import vn.ishare.common.storage.UploadPolicy;
import vn.ishare.post.dto.response.UploadView;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.PostAttachment;
import vn.ishare.post.entity.TempAttachment;
import vn.ishare.post.enums.AttachmentKind;
import vn.ishare.post.enums.FileFormat;
import vn.ishare.post.repository.PostAttachmentRepository;
import vn.ishare.post.repository.TempAttachmentRepository;
import vn.ishare.post.service.interfaces.PostAttachmentService;

@Service
public class PostAttachmentServiceImpl implements PostAttachmentService {

	private static final UploadPolicy IMAGE_POLICY = new UploadPolicy(5 * UploadPolicy.MB, UploadPolicy.IMAGE_TYPES);
	private static final UploadPolicy DOCUMENT_POLICY = new UploadPolicy(10 * UploadPolicy.MB, UploadPolicy.DOCUMENT_TYPES);
	private static final String TEMP_FOLDER = "posts/temp";

	private static final Map<String, FileFormat> MIME_TO_FORMAT = Map.of(
		"image/jpeg", FileFormat.JPEG,
		"image/png", FileFormat.PNG,
		"image/webp", FileFormat.WEBP,
		"application/pdf", FileFormat.PDF,
		"application/vnd.openxmlformats-officedocument.wordprocessingml.document", FileFormat.DOCX,
		"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", FileFormat.XLSX,
		"application/vnd.openxmlformats-officedocument.presentationml.presentation", FileFormat.PPTX
	);

	private final FileStorage fileStorage;
	private final TempAttachmentRepository tempRepo;
	private final PostAttachmentRepository attachmentRepo;
	private final Clock clock;

	public PostAttachmentServiceImpl(
		FileStorage fileStorage,
		TempAttachmentRepository tempRepo,
		PostAttachmentRepository attachmentRepo,
		Clock clock) {
		this.fileStorage = fileStorage;
		this.tempRepo = tempRepo;
		this.attachmentRepo = attachmentRepo;
		this.clock = clock;
	}

	@Override
	public UploadView uploadTemp(CurrentUser actor, MultipartFile file) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		if (file == null || file.isEmpty()) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Tệp tải lên không được trống");
		}
		String contentType = normalizeMime(file.getContentType());
		FileFormat format = MIME_TO_FORMAT.get(contentType);
		if (format == null) {
			throw new BusinessException(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE, "Định dạng tệp không được hỗ trợ");
		}
		boolean isImage = UploadPolicy.IMAGE_TYPES.contains(contentType);
		UploadPolicy policy = isImage ? IMAGE_POLICY : DOCUMENT_POLICY;
		if (file.getSize() > policy.maxBytes()) {
			throw new BusinessException(CommonErrorCode.PAYLOAD_TOO_LARGE, "Dung lượng tệp vượt quá giới hạn cho phép");
		}

		StoredFile stored = fileStorage.store(file, policy, TEMP_FOLDER);
		AttachmentKind kind = isImage ? AttachmentKind.IMAGE : AttachmentKind.DOCUMENT;
		String fileName = Objects.requireNonNullElse(stored.originalName(), "attachment");
		TempAttachment saved;
		try {
			saved = tempRepo.save(new TempAttachment(
				actor.userId(),
				kind,
				format,
				(int) stored.bytes(),
				stored.url(),
				fileName,
				stored.publicId(),
				stored.resourceType(),
				clock.instant()));
		} catch (RuntimeException ex) {
			try {
				fileStorage.delete(stored);
			} catch (RuntimeException suppressed) {
				ex.addSuppressed(suppressed);
			}
			throw ex;
		}
		long id = saved.getId() != null ? saved.getId() : 0L;
		return new UploadView(id, saved.getKind(), saved.getFileFormat(), saved.getFileSize(), saved.getFileUrl(), saved.getFileName());
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public List<PostAttachment> claimForPost(long actorId, Post post, List<Long> tempIds) {
		if (tempIds == null || tempIds.isEmpty()) {
			return List.of();
		}
		List<Long> uniqueIds = new ArrayList<>(new LinkedHashSet<>(tempIds));
		List<TempAttachment> rows = tempRepo.findByIdInAndUploaderIdAndClaimedPostIdIsNull(uniqueIds, actorId);
		if (rows.size() != uniqueIds.size()) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Tệp đính kèm tạm không hợp lệ hoặc đã được sử dụng");
		}
		long postId = Objects.requireNonNull(post.getId(), "Post chưa có ID khi gắn tệp");
		List<PostAttachment> attachments = new ArrayList<>(rows.size());
		for (TempAttachment temp : rows) {
			temp.markClaimed(postId);
			attachments.add(PostAttachment.of(
				temp.getKind(),
				temp.getFileFormat(),
				temp.getFileSize(),
				temp.getFileUrl(),
				temp.getFileName(),
				temp.getPublicId(),
				temp.getResourceType(),
				post));
		}
		tempRepo.saveAll(rows);
		return attachmentRepo.saveAll(attachments);
	}

	@Override
	public void deleteAfterCommit(List<StoredFile> files) {
		if (files == null || files.isEmpty()) {
			return;
		}
		for (StoredFile file : files) {
			if (file.publicId() == null || file.publicId().isBlank()) {
				continue;
			}
			try {
				fileStorage.delete(file);
			} catch (RuntimeException ignored) {
				// Best-effort post-commit orphan cleanup
			}
		}
	}

	private static String normalizeMime(@Nullable String raw) {
		if (raw == null) {
			return "";
		}
		int semicolon = raw.indexOf(';');
		String base = semicolon >= 0 ? raw.substring(0, semicolon) : raw;
		return base.trim().toLowerCase(Locale.ROOT);
	}
}
