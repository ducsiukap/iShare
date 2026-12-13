package vn.ishare.post.controller;

import io.swagger.v3.oas.annotations.Parameter;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.post.dto.response.UploadView;
import vn.ishare.post.service.interfaces.PostAttachmentService;

@RestController
public class AttachmentController {

	private final PostAttachmentService service;

	public AttachmentController(PostAttachmentService service) {
		this.service = service;
	}

	@PostMapping(value = ApiPaths.V1 + "/attachments/temp", consumes = "multipart/form-data")
	public ResponseEntity<ApiResponse<UploadView>> uploadTemp(
		@Parameter(hidden = true) CurrentUser actor,
		@RequestParam("file") MultipartFile file,
		MultipartHttpServletRequest request) {
		if (!request.getParameterMap().isEmpty()
			|| !request.getMultiFileMap().keySet().equals(Set.of("file"))
			|| request.getFiles("file").size() != 1) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST);
		}
		UploadView view = service.uploadTemp(actor, file);
		return ResponseEntity.ok()
			.header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Đã tải tệp tạm", view));
	}
}
