package vn.ishare.post.controller;

import io.swagger.v3.oas.annotations.Parameter;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.post.dto.response.PostLockView;
import vn.ishare.post.enums.LockLevel;
import vn.ishare.post.service.interfaces.PostLockService;

@RestController
@RequestMapping(ApiPaths.V1 + "/posts")
public class PostLockController {

	private final PostLockService lockService;

	public PostLockController(PostLockService lockService) {
		this.lockService = lockService;
	}

	@PutMapping("/{postId}/lock")
	public ResponseEntity<ApiResponse<PostLockView>> setLock(
		@Parameter(hidden = true) CurrentUser actor,
		@PathVariable long postId,
		@RequestBody Map<String, Object> body) {
		if (body == null || body.size() != 1 || !(body.get("level") instanceof String rawLevel)) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Yêu cầu chỉ được chứa trường level hợp lệ");
		}
		final LockLevel level;
		try {
			level = LockLevel.valueOf(rawLevel);
		} catch (IllegalArgumentException ex) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Mức khóa không hợp lệ");
		}
		PostLockView view = lockService.setLock(actor, postId, level);
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Đã cập nhật trạng thái khóa bài viết", view));
	}
}
