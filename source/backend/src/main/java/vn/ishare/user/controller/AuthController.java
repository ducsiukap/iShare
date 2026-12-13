package vn.ishare.user.controller;

import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.user.dto.request.RefreshRequest;
import vn.ishare.user.dto.response.AuthView;
import vn.ishare.user.service.interfaces.SessionService;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;

/**
 * Email login and refresh; registration and logout have separate owner tasks.
 */
@RestController
@RequestMapping(ApiPaths.V1 + "/auth")
public class AuthController {
    private final SessionService sessions;
    private final vn.ishare.user.service.interfaces.AuthService authentication;

    public AuthController(SessionService sessions, vn.ishare.user.service.interfaces.AuthService authentication) {
        this.sessions = sessions;
        this.authentication = authentication;
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthView>> login(
            @Valid @RequestBody vn.ishare.user.dto.request.LoginRequest request) {
        AuthView auth;
        try {
            auth = authentication.login(request);
        } catch (BusinessException safe) {
            throw safe;
        } catch (RuntimeException failure) {
            throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new ApiResponse<>(200, "Đăng nhập thành công", auth));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthView>> refresh(@Valid @RequestBody RefreshRequest request) {
        AuthView auth;
        try {
            auth = sessions.refresh(request.refreshToken());
        } // Includes commit before response construction.
        catch (BusinessException safe) {
            throw safe;
        } catch (RuntimeException failure) {
            org.slf4j.LoggerFactory.getLogger(AuthController.class).error("Refresh processing failed ({})",
                    failure.getClass().getSimpleName());
            throw new BusinessException(CommonErrorCode.INTERNAL_ERROR); // No proof/hash-bearing cause reaches advice
                                                                         // logging.
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new ApiResponse<>(200, "LÃ m má»›i phiÃªn thÃ nh cÃ´ng", auth));
    }
}
