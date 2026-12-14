package vn.ishare.discovery.service.impl;
import java.util.List;import org.jspecify.annotations.Nullable;import org.springframework.stereotype.Service;
import vn.ishare.common.security.CurrentUser;import vn.ishare.common.exception.*;
import vn.ishare.discovery.dto.response.*;import vn.ishare.discovery.service.interfaces.EntitySuggestService;import vn.ishare.discovery.spi.*;
@Service
public class EntitySuggestServiceImpl implements EntitySuggestService {
 private final DiscoveryUserPort users;private final DiscoveryTopicPort topics;private final DiscoveryGroupPort groups;private final SearchRateLimiter limiter;
 public EntitySuggestServiceImpl(DiscoveryUserPort users,DiscoveryTopicPort topics,DiscoveryGroupPort groups,SearchRateLimiter limiter){this.users=users;this.topics=topics;this.groups=groups;this.limiter=limiter;}
 public SuggestResult suggest(@Nullable CurrentUser viewer,String ip,@Nullable String q){
  var permit=limiter.acquire(viewer==null?null:viewer.userId(),ip,SearchRateLimiter.RateBucket.SUGGEST);
  if(!permit.allowed())throw new BusinessException(CommonErrorCode.RATE_LIMITED).with("retryAfterSeconds",permit.retryAfterSeconds());
  String text=q==null?"":q.strip();if(text.length()>300)throw new BusinessException(CommonErrorCode.BAD_REQUEST,"Từ khóa tối đa 300 ký tự");return findSecondary(viewer,text);
 }
 public SuggestResult findSecondary(@Nullable CurrentUser viewer,String q){
  if(q==null||q.isBlank())return new SuggestResult(List.of());Long id=viewer==null?null:viewer.userId();
  return new SuggestResult(users.suggestActiveUsers(id,q,3),topics.suggestActiveTags(q,3).stream().map(t->new TagSuggestion(t.id(),t.name())).toList(),
   topics.suggestTopics(q,3).stream().map(t->new TopicSuggestion(t.id(),t.name())).toList(),groups.suggestVisibleGroups(id,q,3).stream().map(g->new GroupSuggestion(g.id(),g.name())).toList());
 }
}
