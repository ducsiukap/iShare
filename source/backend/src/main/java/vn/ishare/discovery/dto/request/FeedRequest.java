package vn.ishare.discovery.dto.request;
import org.jspecify.annotations.Nullable;
public record FeedRequest(String tab,@Nullable String cursor,@Nullable String after,@Nullable String prependCursor) {}
