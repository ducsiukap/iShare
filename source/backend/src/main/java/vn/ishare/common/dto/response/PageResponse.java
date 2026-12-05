package vn.ishare.common.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.Page;

/** Numbered page, preserving Spring Data's zero-based page index and metadata. */
@Schema(description = "Phân trang đánh số từ 0; kiểu items do endpoint xác định")
public record PageResponse<T>(
	@Schema(description = "Dữ liệu trang hiện tại", requiredMode = Schema.RequiredMode.REQUIRED) List<T> items,
	@Schema(description = "Chỉ số trang từ 0", example = "0", minimum = "0",
		requiredMode = Schema.RequiredMode.REQUIRED) int page,
	@Schema(description = "Kích thước trang theo metadata; hạn mức request do API sở hữu quy định", example = "20", minimum = "0",
		requiredMode = Schema.RequiredMode.REQUIRED) int size,
	@Schema(description = "Tổng phần tử khớp bộ lọc", minimum = "0",
		requiredMode = Schema.RequiredMode.REQUIRED) long totalItems,
	@Schema(description = "Tổng số trang", minimum = "0",
		requiredMode = Schema.RequiredMode.REQUIRED) int totalPages) {
	public PageResponse {
		items = List.copyOf(items);
	}

	/** Map entities to DTOs with Page.map(...) before calling this boundary adapter. */
	public static <T> PageResponse<T> from(Page<T> source) {
		Objects.requireNonNull(source);
		return new PageResponse<>(source.getContent(), source.getNumber(), source.getSize(),
			source.getTotalElements(), source.getTotalPages());
	}
}
