package vn.ishare.topic.controller;

import io.swagger.v3.oas.annotations.Parameter;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.dto.response.PageResponse;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.topic.dto.request.TagStatusRequest;
import vn.ishare.topic.dto.response.ModTagItemResponse;
import vn.ishare.topic.dto.response.ModTagItemView;
import vn.ishare.topic.dto.response.TagResponse;
import vn.ishare.topic.dto.response.TagView;
import vn.ishare.topic.service.interfaces.TagService;

@RestController
@RequestMapping(ApiPaths.MOD + "/tags")
public class ModTagController {

	private static final int MIN_PAGE_SIZE = 1;
	private static final int MAX_PAGE_SIZE = 100;

	private final TagService tagService;

	public ModTagController(TagService tagService) {
		this.tagService = tagService;
	}

	@GetMapping
	public ResponseEntity<ApiResponse<PageResponse<ModTagItemResponse>>> listTags(
		@RequestParam(required = false) @Nullable String query,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "20") int size) {
		if (page < 0) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED)
				.with("errors", List.of(Map.of("field", "page", "message", "Chỉ số trang không được âm")));
		}
		if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED)
				.with("errors", List.of(Map.of("field", "size", "message", "Kích thước trang phải trong 1..100")));
		}
		Page<ModTagItemView> viewPage = tagService.listForMod(
			query, PageRequest.of(page, size, Sort.by("name").ascending()));
		PageResponse<ModTagItemResponse> response = PageResponse.from(viewPage.map(ModTagItemResponse::from));
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(new ApiResponse<>(200, "Lấy danh sách Tag thành công", response));
	}

	@PostMapping("/{tagId}/disable")
	public ResponseEntity<ApiResponse<TagResponse>> disable(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long tagId,
		@RequestBody(required = false) @Nullable TagStatusRequest request) {
		String reason = request != null ? request.reason() : null;
		TagView view = tagService.disable(actor, tagId, reason);
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(new ApiResponse<>(200, "Đã vô hiệu hóa Tag", TagResponse.from(view)));
	}

	@PostMapping("/{tagId}/enable")
	public ResponseEntity<ApiResponse<TagResponse>> enable(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long tagId,
		@RequestBody(required = false) @Nullable TagStatusRequest request) {
		String reason = request != null ? request.reason() : null;
		TagView view = tagService.enable(actor, tagId, reason);
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(new ApiResponse<>(200, "Đã kích hoạt lại Tag", TagResponse.from(view)));
	}
}
