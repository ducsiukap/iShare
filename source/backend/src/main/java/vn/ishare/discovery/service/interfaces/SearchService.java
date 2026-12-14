package vn.ishare.discovery.service.interfaces;
import org.jspecify.annotations.Nullable;import vn.ishare.common.security.CurrentUser;import vn.ishare.discovery.dto.request.SearchPostsRequest;import vn.ishare.discovery.dto.response.SearchPageView;
public interface SearchService {SearchPageView search(@Nullable CurrentUser actor,String clientIp,SearchPostsRequest request);}
