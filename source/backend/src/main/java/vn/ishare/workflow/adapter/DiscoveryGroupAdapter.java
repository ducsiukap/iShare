package vn.ishare.workflow.adapter;
import java.util.*;import org.jspecify.annotations.Nullable;import vn.ishare.group.dto.internal.DiscoveryGroupData;
import org.springframework.stereotype.Component;
import vn.ishare.discovery.spi.DiscoveryGroupPort;
import vn.ishare.group.service.interfaces.GroupDiscoveryQueryService;
@Component
public class DiscoveryGroupAdapter implements DiscoveryGroupPort {
 private final GroupDiscoveryQueryService owner;
 public DiscoveryGroupAdapter(GroupDiscoveryQueryService owner){this.owner=owner;}
 public Set<Long> findCurrentJoinedGroupIds(long userId){return owner.findCurrentJoinedGroupIds(userId);}
public Map<Long,DiscoveryGroupData> findGroupMeta(Collection<Long> ids){return owner.findGroupMeta(ids);}
public List<DiscoveryGroupData> suggestVisibleGroups(@Nullable Long viewerId,String q,int limit){return owner.suggestVisibleGroups(viewerId,q,limit);}

}
