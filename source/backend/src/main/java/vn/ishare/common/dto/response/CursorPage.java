package vn.ishare.common.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Keyset page; a null nextCursor marks the end. The owner determines continuation. */
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(description = "Trang theo con trỏ; endpoint sở hữu thứ tự và định dạng cursor")
public record CursorPage<T>(
	@Schema(description = "Dữ liệu trang hiện tại", requiredMode = Schema.RequiredMode.REQUIRED) List<T> items,
	@Schema(description = "Con trỏ trang sau; null khi hết trang", nullable = true,
		requiredMode = Schema.RequiredMode.REQUIRED) String nextCursor) {
	public CursorPage {
		items = List.copyOf(items);
	}

	public static <T> CursorPage<T> last(List<T> items) {
		return new CursorPage<>(items, null);
	}
}
