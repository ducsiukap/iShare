package vn.ishare.discovery.service.impl;
import java.time.Instant;import java.util.Set;import org.jspecify.annotations.Nullable;import org.springframework.stereotype.Component;
import vn.ishare.discovery.enums.FeedTab;import vn.ishare.post.dto.internal.PostDiscoveryData.PostRow;
import vn.ishare.user.dto.internal.DiscoveryAuthor;import vn.ishare.group.dto.internal.DiscoveryGroupData;
@Component
public class FeedEligibility {
 public boolean allowed(FeedTab tab,PostRow row,FeedScopeResolver.FeedScope scope,@Nullable DiscoveryAuthor author,
  @Nullable DiscoveryGroupData group,Set<Long> topicIds,Instant now){
  if(!row.publishState().equals("PUBLISHED")||!row.modState().equals("NORMAL")||row.permanentlyDeleted()||row.removedFromGroup()||row.publishedAt().isAfter(now))return false;
  if(author==null||!Set.of("ACTIVE","BANNED").contains(author.status()))return false;
  if(row.groupId()!=null&&(group==null||group.deleted()||group.modState().equals("HIDDEN")))return false;
  return switch(tab){
   case NEWEST->row.groupId()==null;
   case GROUP->row.groupId()!=null&&scope.joinedGroups().contains(row.groupId());
   case FOLLOWING->(row.groupId()==null||group.privacy().equals("PUBLIC"))&&
    ((!row.anonymous()&&scope.followedUsers().contains(row.authorId()))||topicIds.stream().anyMatch(scope.followedTopics()::contains));
  };
 }
}
