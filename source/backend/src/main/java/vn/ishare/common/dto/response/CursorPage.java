package vn.ishare.common.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** Keyset page; a null nextCursor marks the end. The owner determines continuation. */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record CursorPage<T>(List<T> items, String nextCursor) {
	public CursorPage {
		items = List.copyOf(items);
	}

	public static <T> CursorPage<T> last(List<T> items) {
		return new CursorPage<>(items, null);
	}
}
