package vn.ishare.post.text;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.post.text.RichTextDocument.RichTextMark;
import vn.ishare.post.text.RichTextDocument.RichTextNode;

/** Validates structured rich-text JSON against the allowlisted node/mark schema (v1). */
public final class RichTextValidator {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private static final Set<String> ALLOWED_NODES = Set.of(
		"doc", "paragraph", "heading", "bulletList", "orderedList",
		"listItem", "blockquote", "codeBlock", "hardBreak", "text", "mention"
	);

	private static final Set<String> ALLOWED_MARKS = Set.of(
		"bold", "italic", "underline", "strike", "code", "link"
	);

	private static final int MAX_DEPTH = 32;

	private RichTextValidator() {}

	public static RichTextDocument validate(@Nullable String contentJson) {
		if (contentJson == null || contentJson.isBlank()) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Nội dung không được để trống");
		}
		final RichTextDocument doc;
		try {
			doc = MAPPER.readValue(contentJson, RichTextDocument.class);
		} catch (JacksonException ex) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Định dạng nội dung không hợp lệ");
		}
		if (doc.version() != 1 || !"doc".equals(doc.type()) || doc.content() == null) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Cấu trúc tài liệu nội dung không hợp lệ");
		}
		for (RichTextNode node : doc.content()) {
			validateNode(node, 1);
		}
		return doc;
	}

	private static void validateNode(@Nullable RichTextNode node, int depth) {
		if (node == null || depth > MAX_DEPTH || node.type() == null || !ALLOWED_NODES.contains(node.type())) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Loại khối nội dung không được hỗ trợ");
		}
		if ("doc".equals(node.type())) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Không được lồng tài liệu");
		}
		if ("mention".equals(node.type())) {
			validateMentionAttrs(node.attrs());
		}
		if (node.marks() != null) {
			for (RichTextMark mark : node.marks()) {
				validateMark(mark);
			}
		}
		List<RichTextNode> children = node.content();
		if (children != null) {
			for (RichTextNode child : children) {
				validateNode(child, depth + 1);
			}
		}
	}

	private static void validateMentionAttrs(@Nullable Map<String, Object> attrs) {
		if (attrs == null) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Thẻ nhắc tên thiếu thông tin người dùng");
		}
		Object rawId = attrs.get("userId") != null ? attrs.get("userId") : attrs.get("id");
		if (!(rawId instanceof Number num) || num.longValue() <= 0) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Mã người dùng được nhắc không hợp lệ");
		}
	}

	private static void validateMark(@Nullable RichTextMark mark) {
		if (mark == null || mark.type() == null || !ALLOWED_MARKS.contains(mark.type())) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Định dạng văn bản không được hỗ trợ");
		}
		if ("link".equals(mark.type())) {
			Map<String, Object> attrs = mark.attrs();
			Object hrefObj = attrs != null ? attrs.get("href") : null;
			if (!(hrefObj instanceof String href) || href.isBlank()) {
				throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Liên kết không hợp lệ");
			}
			try {
				URI uri = URI.create(href.trim());
				String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
				if (!"http".equals(scheme) && !"https".equals(scheme)) {
					throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Chỉ hỗ trợ liên kết http hoặc https");
				}
			} catch (IllegalArgumentException ex) {
				throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Liên kết không hợp lệ");
			}
		}
	}
}
