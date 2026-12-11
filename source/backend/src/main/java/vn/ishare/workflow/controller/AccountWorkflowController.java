package vn.ishare.workflow.controller;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.exception.*;
import vn.ishare.user.dto.request.ChangePasswordRequest;
import vn.ishare.user.dto.response.PasswordChangeView;
import vn.ishare.workflow.service.interfaces.AccountWorkflowService;
@RestController
public class AccountWorkflowController {
 private final AccountWorkflowService service;
 public AccountWorkflowController(AccountWorkflowService service){this.service=service;}
 @PutMapping(value="/api/v1/me/password",consumes="application/json")
 public ResponseEntity<ApiResponse<PasswordChangeView>> change(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor,@Valid @RequestBody ChangePasswordRequest input){
  try{service.changePassword(actor,input);return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Đổi mật khẩu thành công",new PasswordChangeView(true)));}
  catch(BusinessException failure){throw failure;}catch(RuntimeException failure){throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);}
 }
}
