package vn.ishare.ai.dto;

import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Content moderation input snapshot (no PDF/DOCX/XLSX/PPTX document attachments). */
public record ScanInput(
	@Nullable String title,
	String plainBody,
	@Nullable PollText poll,
	List<ImageInput> images
) {

	public ScanInput {
		Objects.requireNonNull(plainBody, "plainBody must not be null");
		images = images == null ? List.of() : List.copyOf(images);
	}
}
