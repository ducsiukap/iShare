package vn.ishare.discovery.service.interfaces;
import org.jspecify.annotations.Nullable;import vn.ishare.common.security.CurrentUser;import vn.ishare.discovery.dto.response.SuggestResult;
public interface EntitySuggestService {
 SuggestResult suggest(@Nullable CurrentUser viewer,String clientIp,@Nullable String q);
 SuggestResult findSecondary(@Nullable CurrentUser viewer,String q);
 default SuggestResult suggest(@Nullable CurrentUser viewer,@Nullable String q){return suggest(viewer,"internal",q);}
}
