package vn.ishare.user.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import tools.jackson.databind.JsonNode;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.common.exception.*;
import vn.ishare.user.security.LogoutProofResolver;
import vn.ishare.user.service.interfaces.SessionLogoutService;

@RestController
public class LogoutController {
     private final LogoutProofResolver proofs;
     private final SessionLogoutService logout;

     public LogoutController(LogoutProofResolver proofs, SessionLogoutService logout) {
          this.proofs = proofs;
          this.logout = logout;
     }

     @PostMapping(ApiPaths.V1 + "/auth/logout")
     public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest request,
               @RequestBody(required = false) JsonNode body) {
          try {
               logout.logout(proofs.resolve(request, body));
          } catch (BusinessException safe) {
               throw safe;
          } catch (RuntimeException failure) {
               org.slf4j.LoggerFactory.getLogger(getClass()).error("Logout processing failed ({})",
                         failure.getClass().getSimpleName());
               throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);
          }
          return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(new ApiResponse<>(200, "Đăng xuất thành công", null));
     }
}
