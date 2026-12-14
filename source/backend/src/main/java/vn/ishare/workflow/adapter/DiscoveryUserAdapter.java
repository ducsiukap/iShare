package vn.ishare.workflow.adapter;
import java.util.*;import org.jspecify.annotations.Nullable;import org.springframework.stereotype.Component;
import vn.ishare.discovery.spi.DiscoveryUserPort;import vn.ishare.common.security.CurrentUser;
import vn.ishare.discovery.dto.response.MentionSuggestionView;
import vn.ishare.user.dto.internal.DiscoveryAuthor;import vn.ishare.user.dto.response.UserSuggestion;
import vn.ishare.user.service.interfaces.*;
@Component
public class DiscoveryUserAdapter implements DiscoveryUserPort {
 private final UserDiscoveryQueryService owner;private final UserSearchService search;private final UserMentionQueryService mentions;
 public DiscoveryUserAdapter(UserDiscoveryQueryService owner,UserSearchService search,UserMentionQueryService mentions){this.owner=owner;this.search=search;this.mentions=mentions;}
 public Map<Long,DiscoveryAuthor> findAuthors(Collection<Long> ids){return owner.findAuthors(ids);}
 public List<UserSuggestion> suggestActiveUsers(@Nullable Long viewerId,String q,int limit){return search.suggestUsers(viewerId,q,limit);}
 public List<MentionSuggestionView> suggestMentions(CurrentUser actor,@Nullable String q,@Nullable Long groupId,int limit){return mentions.suggest(actor,q,groupId,limit);}
}
