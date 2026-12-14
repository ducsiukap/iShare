package vn.ishare.group.service.interfaces;
import java.util.*;import org.jspecify.annotations.Nullable;import vn.ishare.group.dto.internal.DiscoveryGroupData;
public interface GroupDiscoveryQueryService {
 Set<Long> findCurrentJoinedGroupIds(long userId);
 Map<Long,DiscoveryGroupData> findGroupMeta(Collection<Long> ids);
 List<DiscoveryGroupData> suggestVisibleGroups(@Nullable Long viewerId,String q,int limit);
}
