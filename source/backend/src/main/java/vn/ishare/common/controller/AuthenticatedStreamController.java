package vn.ishare.common.controller;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.AuthenticatedStreamService;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.common.web.sse.SseHttpLifecycleBridge;
@RestController
public class AuthenticatedStreamController {
 private final AuthenticatedStreamService streams;private final SseHttpLifecycleBridge bridge;
 public AuthenticatedStreamController(AuthenticatedStreamService streams,SseHttpLifecycleBridge bridge){this.streams=streams;this.bridge=bridge;}
 @GetMapping(value = ApiPaths.V1 + "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
 public SseEmitter open(@io.swagger.v3.oas.annotations.Parameter(hidden=true) CurrentUser actor,HttpServletRequest request,HttpServletResponse response){
  var emitter=streams.open(actor);try{bridge.bind(request,emitter);}catch(RuntimeException failure){emitter.complete();throw failure;}
  response.setHeader("Cache-Control","no-store");response.setHeader("X-Accel-Buffering","no");return emitter;
 }
}
