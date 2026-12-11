package vn.ishare.workflow.controller;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.exception.*;
import vn.ishare.user.dto.request.*;
import vn.ishare.user.dto.response.*;
import vn.ishare.workflow.service.interfaces.AccountWorkflowService;
@RestController
public class PasswordResetController {
 private final AccountWorkflowService workflow;
 public PasswordResetController(AccountWorkflowService workflow){this.workflow=workflow;}
 @PostMapping(value="/api/v1/auth/password/forgot",consumes="application/json")
 public ResponseEntity<ApiResponse<ResetRequestView>> request(@Valid @RequestBody ForgotPasswordRequest input){
  try{return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Nếu tài khoản đủ điều kiện, liên kết đặt lại mật khẩu sẽ được gửi đến email của bạn.",workflow.requestReset(input.email())));}
  catch(BusinessException failure){throw failure;}catch(RuntimeException failure){throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);}
 }
 @PostMapping(value="/api/v1/auth/password/reset",consumes="application/json")
 public ResponseEntity<ApiResponse<ResetView>> reset(@Valid @RequestBody ResetRequest input){
  try{return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Đặt lại mật khẩu thành công",workflow.completeReset(input)));}
  catch(BusinessException failure){throw failure;}catch(RuntimeException failure){throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);}
 }
}
