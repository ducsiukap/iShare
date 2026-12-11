package vn.ishare.post.text;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Canonical structured rich-text document (version 1) shared across posts and comments. */
public record RichTextDocument(
	int version,
	String type,
	List<RichTextNode> content
) {
	public record RichTextNode(
		String type,
		@Nullable Map<String, Object> attrs,
		@Nullable String text,
		@Nullable List<RichTextMark> marks,
		@Nullable List<RichTextNode> content
	) {}

	public record RichTextMark(
		String type,
		@Nullable Map<String, Object> attrs
	) {}
}
