package vn.ishare.discovery.controller;
import vn.ishare.common.web.ApiPaths;
import jakarta.servlet.http.HttpServletRequest;import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;import org.jspecify.annotations.Nullable;
import vn.ishare.common.dto.response.ApiResponse;import vn.ishare.common.security.CurrentUser;
import vn.ishare.discovery.dto.request.FeedRequest;import vn.ishare.discovery.dto.response.*;import vn.ishare.discovery.service.interfaces.FeedService;
@RestController @RequestMapping(ApiPaths.V1 + "/feed")
public class FeedController {
 private final FeedService feeds;public FeedController(FeedService feeds){this.feeds=feeds;}
 @GetMapping public ResponseEntity<ApiResponse<FeedPage>> read(HttpServletRequest request,@RequestParam String tab,
  @RequestParam(required=false) @Nullable String cursor,@RequestParam(required=false) @Nullable String after,@RequestParam(required=false) @Nullable String prependCursor){
  return response(feeds.read(actor(request),new FeedRequest(tab,cursor,after,prependCursor)));
 }
 @GetMapping("/new-count") public ResponseEntity<ApiResponse<NewPostsHint>> hint(HttpServletRequest request,@RequestParam String tab,@RequestParam String after){return response(feeds.hasNewer(actor(request),tab,after));}
 private static @Nullable CurrentUser actor(HttpServletRequest request){var value=request.getAttribute(CurrentUser.class.getName());return value instanceof CurrentUser user?user:null;}
 private static <T> ResponseEntity<ApiResponse<T>> response(T value){return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Thành công",value));}
}
