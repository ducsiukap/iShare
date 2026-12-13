package vn.ishare.user.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.common.exception.*;
import vn.ishare.user.dto.request.SetupRequest;
import vn.ishare.user.dto.response.SessionSnapshot;
import vn.ishare.user.service.interfaces.ProfileService;

@RestController
@RequestMapping(ApiPaths.V1 + "/me")
public class ProfileController {
    private final ProfileService service;

    public ProfileController(ProfileService service) {
        this.service = service;
    }

    @PutMapping(value = "/setup", consumes = "application/json")
    public ResponseEntity<ApiResponse<SessionSnapshot>> setup(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor,
            @Valid @RequestBody SetupRequest request) {
        try {
            return ResponseEntity.ok().header("Cache-Control", "no-store").body(
                    new ApiResponse<>(200, "Thiết lập tài khoản thành công", service.completeSetup(actor, request)));
        } catch (BusinessException failure) {
            throw failure;
        } catch (RuntimeException failure) {
            throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);
        }
    }
 @GetMapping("/profile")
 public ResponseEntity<ApiResponse<vn.ishare.user.dto.response.EditProfileView>> editForm(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor){
  try{return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Thành công",service.editForm(actor)));}
  catch(BusinessException failure){throw failure;}catch(RuntimeException failure){throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);}
 }
 @PatchMapping(value="/profile",consumes="application/json")
 public ResponseEntity<ApiResponse<vn.ishare.user.dto.response.ProfileEditResult>> update(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor,@RequestBody vn.ishare.user.dto.request.ProfilePatch patch){
  try{return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Lưu hồ sơ thành công",service.update(actor,patch)));}
  catch(BusinessException failure){throw failure;}catch(RuntimeException failure){throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);}
 }

}
