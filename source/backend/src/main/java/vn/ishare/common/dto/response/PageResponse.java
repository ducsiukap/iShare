package vn.ishare.common.dto.response;

import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.Page;

/** Numbered page, preserving Spring Data's zero-based page index and metadata. */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {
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
