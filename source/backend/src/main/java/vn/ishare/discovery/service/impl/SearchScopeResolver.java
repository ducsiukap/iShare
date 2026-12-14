package vn.ishare.discovery.service.impl;
import java.time.*;import java.util.*;import org.jspecify.annotations.Nullable;import org.springframework.stereotype.Component;
import vn.ishare.common.security.CurrentUser;import vn.ishare.common.exception.*;import vn.ishare.common.util.time.BusinessTime;
import vn.ishare.discovery.dto.request.SearchPostsRequest;import vn.ishare.discovery.enums.*;import vn.ishare.discovery.spi.*;
import vn.ishare.post.dto.internal.PostDiscoveryData.PostRow;import vn.ishare.topic.dto.internal.DiscoveryTaxonomy;
@Component
public class SearchScopeResolver {
 public record Scope(@Nullable Long viewerId,Set<Long> users,Set<Long> topics,Set<Long> groups,@Nullable Instant since){}
 private final DiscoveryInteractionPort interactions;private final DiscoveryGroupPort groups;private final BusinessTime time;
 public SearchScopeResolver(DiscoveryInteractionPort interactions,DiscoveryGroupPort groups,BusinessTime time){this.interactions=interactions;this.groups=groups;this.time=time;}
 public Scope resolve(@Nullable CurrentUser actor,SearchPostsRequest r,Instant now){
  if(actor==null&&r.following())throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
  var followed=actor!=null&&(r.following()||r.topicId()!=null)?interactions.findFollowingScope(actor.userId()):null;
  Instant since=switch(r.time()){case ALL->null;case TODAY->time.startOfDay(now);case THIS_WEEK->time.startOfWeek(now);case THIS_MONTH->time.startOfMonth(now);};
  return new Scope(actor==null?null:actor.userId(),followed==null?Set.of():followed.followedUserIds(),followed==null?Set.of():followed.followedTopicIds(),actor==null?Set.of():groups.findCurrentJoinedGroupIds(actor.userId()),since);
 }
 public boolean allowed(PostRow row,TrendingProjectionReader.Batch batch,Scope scope,SearchPostsRequest r,List<DiscoveryTaxonomy> assignedTopics,List<DiscoveryTaxonomy> assignedTags,Instant now){
  if(!row.publishState().equals("PUBLISHED")||!row.modState().equals("NORMAL")||row.permanentlyDeleted()||row.removedFromGroup()||row.publishedAt().isAfter(now))return false;
  var author=batch.authors().get(row.authorId());if(author==null||!Set.of("ACTIVE","BANNED").contains(author.status()))return false;
  if(row.groupId()!=null){var group=batch.groups().get(row.groupId());if(group==null||group.deleted()||group.modState().equals("HIDDEN")||group.privacy().equals("PRIVATE")&&!scope.groups().contains(row.groupId()))return false;}
  if(scope.since()!=null&&row.publishedAt().isBefore(scope.since()))return false;
  if(r.topicId()!=null&&assignedTopics.stream().noneMatch(t->t.id()==r.topicId()))return false;
  if(r.tag()!=null&&assignedTags.stream().noneMatch(t->t.name().equalsIgnoreCase(r.tag())))return false;
  return !r.following()||!row.anonymous()&&scope.users().contains(row.authorId())||assignedTopics.stream().anyMatch(t->scope.topics().contains(t.id()));
 }
}
