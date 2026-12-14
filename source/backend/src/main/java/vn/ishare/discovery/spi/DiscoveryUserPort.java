package vn.ishare.discovery.spi;
import java.util.*;import org.jspecify.annotations.Nullable;import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.internal.DiscoveryAuthor;import vn.ishare.user.dto.response.UserSuggestion;
import vn.ishare.discovery.dto.response.MentionSuggestionView;
public interface DiscoveryUserPort {
 Map<Long,DiscoveryAuthor> findAuthors(Collection<Long> ids);
 List<UserSuggestion> suggestActiveUsers(@Nullable Long viewerId,String q,int limit);
 List<MentionSuggestionView> suggestMentions(CurrentUser actor,@Nullable String q,@Nullable Long groupId,int limit);
}
