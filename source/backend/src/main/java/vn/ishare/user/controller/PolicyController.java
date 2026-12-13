package vn.ishare.user.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.exception.*;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.user.dto.response.PolicyView;
import vn.ishare.user.service.interfaces.PolicyService;

@RestController
@RequestMapping(ApiPaths.V1 + "/policy")
public class PolicyController {
    private final PolicyService service;

    public PolicyController(PolicyService service) {
        this.service = service;
    }

    @GetMapping("/current")
    public ResponseEntity<ApiResponse<PolicyView>> current() {
        try {
            return ResponseEntity.ok().header("Cache-Control", "no-store")
                    .body(new ApiResponse<>(200, "Thành công", service.current()));
        } catch (BusinessException failure) {
            throw failure;
        } catch (RuntimeException unavailable) {
            throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
        }
    }
}
