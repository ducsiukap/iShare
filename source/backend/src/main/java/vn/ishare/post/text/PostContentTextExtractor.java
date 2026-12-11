package vn.ishare.post.text;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.text.RichTextDocument.RichTextNode;

/** Extracts sanitized plain text and counts Unicode whitespace-separated words from rich-text v1. */
public final class PostContentTextExtractor {

	private static final Pattern UNICODE_WHITESPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

	private static final Set<String> BLOCK_TYPES = Set.of(
		"paragraph", "heading", "listItem", "blockquote", "codeBlock"
	);

	private PostContentTextExtractor() {}

	public static String extractPlainText(@Nullable String contentJson) {
		if (contentJson == null || contentJson.isBlank()) {
			return "";
		}
		RichTextDocument doc = RichTextValidator.validate(contentJson);
		StringBuilder out = new StringBuilder();
		appendBlocks(doc.content(), out);
		return out.toString().strip();
	}

	public static int countWords(@Nullable String title, @Nullable String contentJson) {
		int count = countTokens(title);
		if (contentJson != null && !contentJson.isBlank()) {
			count += countTokens(extractPlainText(contentJson));
		}
		return count;
	}

	private static int countTokens(@Nullable String text) {
		if (text == null || text.isBlank()) {
			return 0;
		}
		String[] tokens = UNICODE_WHITESPACE.split(text.strip());
		int count = 0;
		for (String token : tokens) {
			if (!token.isEmpty()) {
				count++;
			}
		}
		return count;
	}

	private static void appendBlocks(List<RichTextNode> nodes, StringBuilder out) {
		for (RichTextNode node : nodes) {
			if (BLOCK_TYPES.contains(node.type())) {
				if (!out.isEmpty() && out.charAt(out.length() - 1) != '\n') {
					out.append('\n');
				}
				appendInlineOrChildren(node, out);
			} else if ("bulletList".equals(node.type()) || "orderedList".equals(node.type())) {
				if (node.content() != null) {
					appendBlocks(node.content(), out);
				}
			} else {
				appendInlineOrChildren(node, out);
			}
		}
	}

	private static void appendInlineOrChildren(RichTextNode node, StringBuilder out) {
		String type = node.type();
		if ("text".equals(type)) {
			if (node.text() != null) {
				out.append(node.text());
			}
			return;
		}
		if ("hardBreak".equals(type)) {
			out.append('\n');
			return;
		}
		if ("mention".equals(type)) {
			Map<String, Object> attrs = node.attrs();
			Object label = attrs != null ? attrs.get("label") : null;
			if (label instanceof String s && !s.isBlank()) {
				out.append('@').append(s.strip());
			} else if (attrs != null && attrs.get("userId") instanceof Number id) {
				out.append('@').append(id.longValue());
			}
			return;
		}
		if (node.content() != null) {
			appendBlocks(node.content(), out);
		}
	}
}
