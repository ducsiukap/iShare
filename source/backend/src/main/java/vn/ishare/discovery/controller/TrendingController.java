package vn.ishare.discovery.controller;
import vn.ishare.common.web.ApiPaths;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.discovery.dto.response.*;
import vn.ishare.discovery.service.interfaces.TrendingService;
@RestController @RequestMapping(ApiPaths.V1 + "/trending")
public class TrendingController {
 private final TrendingService service;
 public TrendingController(TrendingService service){this.service=service;}
 @GetMapping("/posts") public ResponseEntity<ApiResponse<CursorPage<PostCardView>>> posts(@RequestParam(required=false) @Nullable String cursor){return response(service.posts(cursor));}
 @GetMapping("/topics") public ResponseEntity<ApiResponse<CursorPage<TrendingTopicView>>> topics(@RequestParam(required=false) @Nullable String cursor){return response(service.topics(cursor));}
 @GetMapping("/tags") public ResponseEntity<ApiResponse<CursorPage<TrendingTagView>>> tags(@RequestParam(required=false) @Nullable String cursor){return response(service.tags(cursor));}
 private static <T> ResponseEntity<ApiResponse<T>> response(T data){return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Thành công",data));}
}
