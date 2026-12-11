package vn.ishare.post.dto.response;

import vn.ishare.post.enums.AttachmentKind;
import vn.ishare.post.enums.FileFormat;

public record UploadView(
	long tempId,
	AttachmentKind kind,
	FileFormat fileFormat,
	int fileSize,
	String fileUrl,
	String fileName
) {}
