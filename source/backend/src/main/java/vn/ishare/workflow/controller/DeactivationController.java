package vn.ishare.workflow.controller;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.ObjectMapper;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.exception.*;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.user.dto.response.DeactivatedView;
import vn.ishare.workflow.service.interfaces.DeactivationWorkflow;
@RestController
public class DeactivationController {
 private final DeactivationWorkflow workflow;private final ObjectMapper mapper;
 public DeactivationController(DeactivationWorkflow workflow,ObjectMapper mapper){this.workflow=workflow;this.mapper=mapper;}
 @PostMapping("/api/v1/me/deactivate")
 public ResponseEntity<ApiResponse<DeactivatedView>> deactivate(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor,HttpServletRequest request){
  for(String key:java.util.List.of("targetId","userId","sid"))if(request.getParameterMap().containsKey(key))throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
  if(!request.getParameterMap().isEmpty())throw new BusinessException(CommonErrorCode.BAD_REQUEST);
  try{byte[] bytes=request.getInputStream().readNBytes(4097);if(bytes.length>0){
   if(bytes.length<=4096){var body=mapper.readTree(bytes);if(body!=null && (body.has("targetId") || body.has("userId") || body.has("sid")))throw new BusinessException(CommonErrorCode.ACCESS_DENIED);}
   throw new BusinessException(CommonErrorCode.BAD_REQUEST);
  }}catch(BusinessException failure){throw failure;}catch(Exception invalid){throw new BusinessException(CommonErrorCode.BAD_REQUEST);}
  try{return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Tài khoản đã được vô hiệu hóa",workflow.deactivate(actor)));}
  catch(BusinessException failure){throw failure;}catch(RuntimeException failure){throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);}
 }
}
