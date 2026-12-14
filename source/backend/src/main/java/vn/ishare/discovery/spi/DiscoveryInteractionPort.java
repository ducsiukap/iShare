package vn.ishare.discovery.spi;
import java.util.*;import java.time.Instant;import org.jspecify.annotations.Nullable;
import vn.ishare.interaction.dto.internal.DiscoveryFollowingScope;
public interface DiscoveryInteractionPort {
 DiscoveryFollowingScope findFollowingScope(long userId);
 Map<Long,Long> countActiveBookmarksByPostIds(Collection<Long> ids,@Nullable Instant since);
 Map<Long,Long> countActiveBookmarksByPostIds(Collection<Long> ids,@Nullable Instant since,@Nullable Instant until);
}
