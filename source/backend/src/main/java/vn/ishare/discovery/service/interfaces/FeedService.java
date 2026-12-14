package vn.ishare.discovery.service.interfaces;
import org.jspecify.annotations.Nullable;import vn.ishare.common.security.CurrentUser;
import vn.ishare.discovery.dto.request.FeedRequest;import vn.ishare.discovery.dto.response.*;
public interface FeedService {
 FeedPage read(@Nullable CurrentUser viewer,FeedRequest request);
 NewPostsHint hasNewer(@Nullable CurrentUser viewer,String tab,String after);
}
