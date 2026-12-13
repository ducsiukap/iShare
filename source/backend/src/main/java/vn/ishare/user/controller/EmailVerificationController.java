package vn.ishare.user.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.common.exception.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.request.VerifyEmailRequest;
import vn.ishare.user.dto.response.*;
import vn.ishare.user.service.interfaces.EmailVerificationService;

@RestController
@RequestMapping(ApiPaths.V1 + "/auth")
public class EmailVerificationController {
    private final EmailVerificationService service;

    public EmailVerificationController(EmailVerificationService service) {
        this.service = service;
    }

    @PostMapping("/verify-email")
    public ResponseEntity<ApiResponse<AuthView>> verify(@Valid @RequestBody VerifyEmailRequest request) {
        try {
            return ResponseEntity.ok().header("Cache-Control", "no-store").body(new ApiResponse<>(200,
                    "Xác minh email thành công", service.verify(request.token(), request.device())));
        } catch (BusinessException failure) {
            throw failure;
        } catch (RuntimeException failure) {
            throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);
        }
    }

    @PostMapping("/register/resend")
    public ResponseEntity<ApiResponse<VerificationView>> resend(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor,
            @RequestBody(required = false) tools.jackson.databind.JsonNode body,
            @RequestParam java.util.Map<String, String> parameters) {
        try {
            if (body != null || !parameters.isEmpty())
                throw new BusinessException(CommonErrorCode.BAD_REQUEST);
            return ResponseEntity.ok().header("Cache-Control", "no-store")
                    .body(new ApiResponse<>(200, "Đã xử lý yêu cầu gửi lại", service.resend(actor)));
        } catch (BusinessException failure) {
            throw failure;
        } catch (RuntimeException failure) {
            throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);
        }
    }
}
