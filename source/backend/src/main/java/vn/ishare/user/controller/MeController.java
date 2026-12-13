package vn.ishare.user.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.user.dto.response.SessionSnapshot;
import vn.ishare.user.service.interfaces.SessionService;
import vn.ishare.user.service.interfaces.EmailVerificationService;
import vn.ishare.user.dto.response.VerificationView;

@RestController
@RequestMapping(ApiPaths.V1 + "/me")
public class MeController {
    private final SessionService sessions;
    private final EmailVerificationService verification;

    public MeController(SessionService sessions, EmailVerificationService verification) {
        this.sessions = sessions;
        this.verification = verification;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<SessionSnapshot>> me(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor) {
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(new ApiResponse<>(200, "Thành công", sessions.snapshot(actor)));
    }

    @GetMapping("/verification")
    public ResponseEntity<ApiResponse<VerificationView>> verification(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor) {
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(new ApiResponse<>(200, "Thành công", verification.status(actor)));
    }
}
