package vn.ishare.user.controller;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.common.exception.*;
import vn.ishare.user.service.interfaces.AvatarService;
import vn.ishare.user.dto.response.AvatarChangeView;

@RestController
public class AvatarController {
     private final AvatarService service;

     public AvatarController(AvatarService service) {
          this.service = service;
     }

     @PutMapping(value = ApiPaths.V1 + "/me/avatar", consumes = "multipart/form-data")
     public ResponseEntity<ApiResponse<AvatarChangeView>> change(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor,
               @RequestParam("file") MultipartFile file,
               org.springframework.web.multipart.MultipartHttpServletRequest request) {
          try {
               if (!request.getParameterMap().isEmpty()
                         || !request.getMultiFileMap().keySet().equals(java.util.Set.of("file"))
                         || request.getFiles("file").size() != 1)
                    throw new BusinessException(CommonErrorCode.BAD_REQUEST);
               return ResponseEntity.ok().header("Cache-Control", "no-store")
                         .body(new ApiResponse<>(200, "Đã cập nhật ảnh đại diện", service.change(actor, file)));
          } catch (BusinessException failure) {
               throw failure;
          } catch (RuntimeException failure) {
               throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
          }
     }

     @GetMapping(ApiPaths.ADMIN + "/avatar-assets")
     public ApiResponse<java.util.List<vn.ishare.user.dto.response.AvatarAssetInventory>> inventory(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor,
               @RequestParam(defaultValue = "0") long after, jakarta.servlet.http.HttpServletResponse response) {
          response.setHeader("Cache-Control", "no-store");
          return new ApiResponse<>(200, "Thành công", service.inventory(actor, after));
     }

     @PostMapping(ApiPaths.ADMIN + "/avatar-assets/{id}/reconcile")
     public ApiResponse<String> reconcile(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor, @PathVariable long id,
               jakarta.servlet.http.HttpServletResponse response) {
          response.setHeader("Cache-Control", "no-store");
          return new ApiResponse<>(200, "Đã đối soát tài nguyên", service.reconcile(actor, id));
     }
}
