package vn.ishare.interaction.dto.internal;
import java.util.Set;
public record DiscoveryFollowingScope(Set<Long> followedUserIds,Set<Long> followedTopicIds) {
 public DiscoveryFollowingScope {followedUserIds=Set.copyOf(followedUserIds);followedTopicIds=Set.copyOf(followedTopicIds);}
}
