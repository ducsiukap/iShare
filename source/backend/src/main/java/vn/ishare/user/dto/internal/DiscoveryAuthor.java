package vn.ishare.user.dto.internal;
import org.jspecify.annotations.Nullable;
/** Private projection: isHeavyWarning never appears in public cards. */
public record DiscoveryAuthor(long id,String status,@Nullable String username,@Nullable String displayName,@Nullable String avatarUrl,boolean isHeavyWarning) {}
