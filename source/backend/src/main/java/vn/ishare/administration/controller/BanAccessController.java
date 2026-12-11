package vn.ishare.administration.controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.administration.dto.response.BanAccessView;
import vn.ishare.administration.service.interfaces.BanAccessQueryService;
@RestController
public class BanAccessController {
 private final BanAccessQueryService bans;
 public BanAccessController(BanAccessQueryService bans){this.bans=bans;}
 @GetMapping("/api/v1/me/ban") public ResponseEntity<ApiResponse<BanAccessView>> current(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor){
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new ApiResponse<>(200,"Thông tin lệnh khóa hiện hành",bans.currentForSelf(actor)));
 }
}
