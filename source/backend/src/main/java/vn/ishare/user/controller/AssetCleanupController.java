package vn.ishare.user.controller;

import org.springframework.web.bind.annotation.*;
import vn.ishare.common.security.*;
import vn.ishare.common.exception.*;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.user.service.interfaces.UserAssetCleanupService;

@RestController
public class AssetCleanupController {
     private final AccountGate gate;
     private final UserAssetCleanupService service;

     public AssetCleanupController(AccountGate gate, UserAssetCleanupService service) {
          this.gate = gate;
          this.service = service;
     }

     @PostMapping(ApiPaths.ADMIN + "/user-asset-cleanup/{id}/repair")
     public ApiResponse<UserAssetCleanupService.CleanupOutcome> repair(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor, @PathVariable long id,
               jakarta.servlet.http.HttpServletResponse response) {
          response.setHeader("Cache-Control", "no-store");
          var decision = gate.check(actor, RequestOperation.ADMIN);
          if (!decision.allowed())
               throw new BusinessException(decision.status() == 401 ? CommonErrorCode.UNAUTHENTICATED
                         : decision.status() == 503 ? CommonErrorCode.SERVICE_UNAVAILABLE
                                   : CommonErrorCode.ACCESS_DENIED);
          return new ApiResponse<>(200, "Đã đối soát kế hoạch tài nguyên", service.deleteAfterCommit(id));
     }

     @GetMapping(ApiPaths.ADMIN + "/user-asset-cleanup")
     public ApiResponse<java.util.List<UserAssetCleanupService.PlanView>> inventory(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor,
               @RequestParam(defaultValue = "0") long after, jakarta.servlet.http.HttpServletResponse response) {
          response.setHeader("Cache-Control", "no-store");
          var decision = gate.check(actor, RequestOperation.ADMIN);
          if (!decision.allowed())
               throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
          return new ApiResponse<>(200, "Thành công", service.inventory(after));
     }
}
