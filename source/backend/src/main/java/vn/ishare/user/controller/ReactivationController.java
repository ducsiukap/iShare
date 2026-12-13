package vn.ishare.user.controller;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.exception.*;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.user.dto.internal.ReactivationOutcome;
import vn.ishare.user.dto.request.*;
import vn.ishare.user.dto.response.*;
import vn.ishare.user.service.impl.ReactivationFacade;
@RestController
public class ReactivationController {
 private final ReactivationFacade facade;
 public ReactivationController(ReactivationFacade facade){this.facade=facade;}
 @PostMapping(value = ApiPaths.V1 + "/auth/reactivate/request", consumes = "application/json")
 public ResponseEntity<ApiResponse<CodeRequestView>> request(@Valid @RequestBody ForgotPasswordRequest input){
  try{return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Nếu tài khoản đủ điều kiện, mã kích hoạt lại sẽ được gửi đến email của bạn.",facade.requestCode(input.email())));}
  catch(BusinessException failure){throw failure;}catch(RuntimeException failure){throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);}
 }
 @PostMapping(value = ApiPaths.V1 + "/auth/reactivate", consumes = "application/json")
 public ResponseEntity<ApiResponse<ReactivationView>> confirm(@Valid @RequestBody ReactivateRequest input){
  try{
   var result=facade.confirm(input);
   if(result instanceof ReactivationOutcome.WrongCode wrong) throw new BusinessException(CommonErrorCode.BAD_REQUEST,"Mã kích hoạt không đúng").with("remainingAttempts",wrong.remainingAttempts());
   if(result instanceof ReactivationOutcome.CodeInvalidated) throw new BusinessException(CommonErrorCode.BAD_REQUEST,"Mã đã mất hiệu lực. Vui lòng yêu cầu mã mới.").with("remainingAttempts",0);
   var active=(ReactivationOutcome.Active)result;
   return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Kích hoạt lại tài khoản thành công",new ReactivationView("ACTIVE",active.auth())));
  }catch(BusinessException failure){throw failure;}catch(RuntimeException failure){throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);}
 }
}
