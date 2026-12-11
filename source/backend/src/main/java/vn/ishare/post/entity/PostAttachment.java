package vn.ishare.post.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.AttachmentKind;
import vn.ishare.post.enums.FileFormat;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "post_attachments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostAttachment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "kind", nullable = false, length = 30)
	private AttachmentKind kind;

	@Enumerated(EnumType.STRING)
	@Column(name = "file_format", nullable = false, length = 30)
	private FileFormat fileFormat;

	@Column(name = "file_size", nullable = false)
	private int fileSize;

	@Column(name = "file_url", nullable = false, columnDefinition = "text")
	private String fileUrl;

	@Column(name = "file_name", nullable = false, columnDefinition = "text")
	private String fileName;

	@Column(name = "public_id", nullable = true, length = 255)
	private @Nullable String publicId;

	@Column(name = "resource_type", nullable = true, length = 40)
	private @Nullable String resourceType;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "post_id", nullable = false)
	private @Nullable Post post;

	public PostAttachment(
		AttachmentKind kind,
		FileFormat fileFormat,
		int fileSize,
		String fileUrl,
		String fileName,
		Post post) {
		Objects.requireNonNull(kind, "Trường kind không được trống");
		Objects.requireNonNull(fileFormat, "Trường fileFormat không được trống");
		Objects.requireNonNull(fileUrl, "Trường fileUrl không được trống");
		Objects.requireNonNull(fileName, "Trường fileName không được trống");
		validatePost(post);
		this.kind = kind;
		this.fileFormat = fileFormat;
		this.fileSize = fileSize;
		this.fileUrl = fileUrl;
		this.fileName = fileName;
		changePost(post);
	}

	private void validatePost(@Nullable Post value) {
		Objects.requireNonNull(value, "Quan hệ post không được trống");
		if (value != null) value.getAttachments().size();
		if (post != null) post.getAttachments().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkAttachments(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkAttachments(this);
		if (value != null) value.linkAttachments(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	/** Creates an attachment with StoredFile identity without initializing post.attachments. */
	public static PostAttachment of(
		AttachmentKind kind,
		FileFormat fileFormat,
		int fileSize,
		String fileUrl,
		String fileName,
		@Nullable String publicId,
		@Nullable String resourceType,
		Post post) {
		Objects.requireNonNull(kind);
		Objects.requireNonNull(fileFormat);
		Objects.requireNonNull(fileUrl);
		Objects.requireNonNull(fileName);
		Objects.requireNonNull(post);
		PostAttachment att = new PostAttachment();
		att.kind = kind;
		att.fileFormat = fileFormat;
		att.fileSize = fileSize;
		att.fileUrl = fileUrl;
		att.fileName = fileName;
		att.publicId = publicId;
		att.resourceType = resourceType;
		att.post = post;
		return att;
	}
}
