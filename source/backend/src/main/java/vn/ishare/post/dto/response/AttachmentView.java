package vn.ishare.post.dto.response;

import vn.ishare.post.enums.AttachmentKind;
import vn.ishare.post.enums.FileFormat;

public record AttachmentView(
	long id,
	AttachmentKind kind,
	FileFormat fileFormat,
	int fileSize,
	String fileUrl,
	String fileName
) {}
