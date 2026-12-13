package vn.ishare.user.controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.user.dto.response.SettingsPasswordView;
import vn.ishare.user.service.interfaces.UserSettingsService;
@RestController
public class UserSettingsController {
 private final UserSettingsService service;
 public UserSettingsController(UserSettingsService service){this.service=service;}
 @GetMapping(ApiPaths.V1 + "/me/settings")
 public ResponseEntity<ApiResponse<SettingsPasswordView>> settings(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor){return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Thành công",service.passwordSettings(actor)));}
}
