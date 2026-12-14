package vn.ishare.discovery.dto.response;
import org.jspecify.annotations.Nullable;
public record PublicAuthorView(long id,String username,String displayName,@Nullable String avatarUrl,boolean isBanned) {}
