package vn.ishare.workflow.controller;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.exception.*;
import vn.ishare.workflow.dto.response.ProfileView;
import vn.ishare.workflow.service.interfaces.ProfileReadWorkflow;
@RestController
public class ProfileReadController {
 private final ProfileReadWorkflow service;
 public ProfileReadController(ProfileReadWorkflow service){this.service=service;}
 @GetMapping("/api/v1/users/by-username/{username}")
 public ResponseEntity<ApiResponse<ProfileView>> view(@PathVariable String username,HttpServletRequest request){
  Object state=request.getAttribute(CurrentUser.class.getName());Optional<CurrentUser> actor=state instanceof CurrentUser verified?Optional.of(verified):Optional.empty();
  try{return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Thành công",service.view(username,actor)));}
  catch(BusinessException failure){throw failure;}catch(RuntimeException failure){throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);}
 }
}
