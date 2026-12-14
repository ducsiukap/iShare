package vn.ishare.discovery.service.impl;
import java.util.*;import java.nio.charset.StandardCharsets;import java.security.*;
import org.springframework.stereotype.Component;import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;import vn.ishare.common.exception.*;
import vn.ishare.discovery.enums.FeedTab;import vn.ishare.discovery.spi.*;
@Component
public class FeedScopeResolver {
 public record FeedScope(@Nullable Long viewerId,Set<Long> followedUsers,Set<Long> followedTopics,Set<Long> joinedGroups,String fingerprint){
  public FeedScope {followedUsers=Set.copyOf(followedUsers);followedTopics=Set.copyOf(followedTopics);joinedGroups=Set.copyOf(joinedGroups);}
  public boolean noRelation(FeedTab tab){return tab==FeedTab.FOLLOWING&&followedUsers.isEmpty()&&followedTopics.isEmpty()||tab==FeedTab.GROUP&&joinedGroups.isEmpty();}
 }
 private final DiscoveryInteractionPort interactions;private final DiscoveryGroupPort groups;
 public FeedScopeResolver(DiscoveryInteractionPort interactions,DiscoveryGroupPort groups){this.interactions=interactions;this.groups=groups;}
 public FeedScope resolve(@Nullable CurrentUser viewer,FeedTab tab){
  if(viewer==null&&tab!=FeedTab.NEWEST)throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
  Set<Long> users=Set.of(),topics=Set.of(),joined=Set.of();
  if(tab==FeedTab.FOLLOWING){var scope=interactions.findFollowingScope(viewer.userId());users=scope.followedUserIds();topics=scope.followedTopicIds();}
  if(tab==FeedTab.GROUP)joined=groups.findCurrentJoinedGroupIds(viewer.userId());
  String source=tab+"|"+(viewer==null?"guest":viewer.userId())+"|"+new TreeSet<>(users)+"|"+new TreeSet<>(topics)+"|"+new TreeSet<>(joined);
  try{return new FeedScope(viewer==null?null:viewer.userId(),users,topics,joined,HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(source.getBytes(StandardCharsets.UTF_8))));}
  catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
 }
}
