package vn.ishare.post.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.enums.AttachmentKind;
import vn.ishare.post.enums.FileFormat;

@Entity
@Table(name = "temp_attachments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TempAttachment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private @Nullable Long id;

	@Column(name = "uploader_id", nullable = false)
	private long uploaderId;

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

	@Column(name = "public_id", nullable = false, length = 255)
	private String publicId;

	@Column(name = "resource_type", nullable = false, length = 40)
	private String resourceType;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz")
	private Instant createdAt;

	@Column(name = "claimed_post_id", nullable = true)
	private @Nullable Long claimedPostId;

	public TempAttachment(
		long uploaderId,
		AttachmentKind kind,
		FileFormat fileFormat,
		int fileSize,
		String fileUrl,
		String fileName,
		String publicId,
		String resourceType,
		Instant createdAt) {
		this.uploaderId = uploaderId;
		this.kind = Objects.requireNonNull(kind);
		this.fileFormat = Objects.requireNonNull(fileFormat);
		this.fileSize = fileSize;
		this.fileUrl = Objects.requireNonNull(fileUrl);
		this.fileName = Objects.requireNonNull(fileName);
		this.publicId = Objects.requireNonNull(publicId);
		this.resourceType = Objects.requireNonNull(resourceType);
		this.createdAt = Objects.requireNonNull(createdAt);
	}

	public void markClaimed(long postId) {
		this.claimedPostId = postId;
	}
}
