package vn.ishare.discovery.dto.response;
import java.util.List;import org.jspecify.annotations.Nullable;
public record FeedPage(List<PostCardView> items,@Nullable String head,@Nullable String nextCursor,
 @Nullable String prependCursor,boolean hasMore,String scopeFingerprint,@Nullable String emptyReason) {
 public FeedPage {items=List.copyOf(items);}
}
