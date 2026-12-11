package vn.ishare.user.dto.response;
import java.time.Instant;
/** Admin-only repair metadata; never part of public profile responses. */
public record AvatarAssetInventory(long id,long userId,String publicId,String state,Instant createdAt,String legacyAvatarUrl) {}
