package vn.ishare.user.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.user.dto.request.PolicyConsentRequest;
import vn.ishare.user.dto.response.AccessView;
import vn.ishare.user.service.interfaces.PolicyService;

@RestController
@RequestMapping(ApiPaths.V1 + "/me/policy-consent")
public class PolicyConsentController {
    private final PolicyService service;

    public PolicyConsentController(PolicyService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AccessView>> accept(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor,
            @Valid @RequestBody PolicyConsentRequest input) {
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(new ApiResponse<>(200, "Thành công", service.accept(actor, input.policyVersionId())));
    }
}
