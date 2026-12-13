package vn.ishare.user.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.exception.*;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.user.dto.request.RegisterRequest;
import vn.ishare.user.dto.response.RegistrationView;
import vn.ishare.user.service.interfaces.RegistrationService;

@RestController
@RequestMapping(ApiPaths.V1 + "/auth/register")
public class RegistrationController {
    private final RegistrationService service;

    public RegistrationController(RegistrationService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RegistrationView>> register(@Valid @RequestBody RegisterRequest request) {
        try {
            return ResponseEntity.status(201).header("Cache-Control", "no-store")
                    .body(new ApiResponse<>(201, "Đăng ký thành công", service.register(request)));
        } catch (BusinessException failure) {
            throw failure;
        } catch (RuntimeException failure) {
            throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);
        }
    }
}
