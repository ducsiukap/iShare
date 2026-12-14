package vn.ishare.workflow.adapter;
import java.util.*;import java.time.Instant;import org.jspecify.annotations.Nullable;import vn.ishare.interaction.dto.internal.DiscoveryFollowingScope;
import org.springframework.stereotype.Component;
import vn.ishare.discovery.spi.DiscoveryInteractionPort;
import vn.ishare.interaction.service.interfaces.InteractionDiscoveryQueryService;
@Component
public class DiscoveryInteractionAdapter implements DiscoveryInteractionPort {
 private final InteractionDiscoveryQueryService owner;
 public DiscoveryInteractionAdapter(InteractionDiscoveryQueryService owner){this.owner=owner;}
 public DiscoveryFollowingScope findFollowingScope(long userId){return owner.findFollowingScope(userId);}
public Map<Long,Long> countActiveBookmarksByPostIds(Collection<Long> ids,@Nullable Instant since){return owner.countActiveBookmarksByPostIds(ids,since);}
public Map<Long,Long> countActiveBookmarksByPostIds(Collection<Long> ids,@Nullable Instant since,@Nullable Instant until){return owner.countActiveBookmarksByPostIds(ids,since,until);}

}
