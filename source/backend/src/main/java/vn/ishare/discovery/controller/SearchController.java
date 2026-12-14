package vn.ishare.discovery.controller;
import vn.ishare.common.web.ApiPaths;
import java.util.Locale;import org.springframework.http.ResponseEntity;import org.springframework.web.bind.annotation.*;import jakarta.servlet.http.HttpServletRequest;
import vn.ishare.common.dto.response.ApiResponse;import vn.ishare.common.security.CurrentUser;import vn.ishare.common.exception.*;
import vn.ishare.discovery.service.interfaces.*;import vn.ishare.discovery.dto.request.SearchPostsRequest;import vn.ishare.discovery.dto.response.*;import vn.ishare.discovery.enums.*;
@RestController @RequestMapping(ApiPaths.V1 + "/search")
public class SearchController {
 private final EntitySuggestService suggestions;private final SearchService searches;
 public SearchController(EntitySuggestService suggestions,SearchService searches){this.suggestions=suggestions;this.searches=searches;}
 @GetMapping("/suggest") public ResponseEntity<ApiResponse<SuggestResult>> suggest(HttpServletRequest request,@RequestParam(name="q",required=false)String q){return response(suggestions.suggest(actor(request),request.getRemoteAddr(),q));}
 @GetMapping("/posts") public ResponseEntity<ApiResponse<SearchPageView>> posts(HttpServletRequest request,
  @RequestParam(name="q",required=false)String q,@RequestParam(name="topicId",required=false)Long topicId,@RequestParam(name="tag",required=false)String tag,
  @RequestParam(name="time",defaultValue="ALL")String time,@RequestParam(name="following",defaultValue="false")boolean following,
  @RequestParam(name="sort",defaultValue="RELEVANCE")String sort,@RequestParam(name="cursor",required=false)String cursor){
  try{return response(searches.search(actor(request),request.getRemoteAddr(),new SearchPostsRequest(q,topicId,tag,SearchTimeRange.valueOf(time.toUpperCase(Locale.ROOT)),following,SearchSort.valueOf(sort.toUpperCase(Locale.ROOT)),cursor)));}
  catch(IllegalArgumentException ex){throw new BusinessException(CommonErrorCode.BAD_REQUEST,"Tham số tìm kiếm không hợp lệ");}
 }
 private static CurrentUser actor(HttpServletRequest r){Object p=r.getAttribute(CurrentUser.class.getName());return p instanceof CurrentUser user?user:null;}
 private static <T>ResponseEntity<ApiResponse<T>> response(T data){return ResponseEntity.ok().header("Cache-Control","no-store").body(new ApiResponse<>(200,"Thành công",data));}
}
