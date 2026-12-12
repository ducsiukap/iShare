package vn.ishare.post.text;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.text.RichTextDocument.RichTextNode;

/** Extracts distinct target user IDs from structured mention atoms in rich-text v1. */
public final class RichTextMentionParser {

	private RichTextMentionParser() {}

	public static Set<Long> extractDistinctUserIds(@Nullable String contentJson) {
		if (contentJson == null || contentJson.isBlank()) {
			return Set.of();
		}
		RichTextDocument doc = RichTextValidator.validate(contentJson);
		Set<Long> ids = new LinkedHashSet<>();
		collect(doc.content(), ids);
		return Set.copyOf(ids);
	}

	private static void collect(@Nullable List<RichTextNode> nodes, Set<Long> ids) {
		if (nodes == null) {
			return;
		}
		for (RichTextNode node : nodes) {
			if ("mention".equals(node.type()) && node.attrs() != null) {
				Object rawId = node.attrs().get("userId") != null ? node.attrs().get("userId") : node.attrs().get("id");
				if (rawId instanceof Number num && num.longValue() > 0) {
					ids.add(num.longValue());
				}
			}
			collect(node.content(), ids);
		}
	}
}
