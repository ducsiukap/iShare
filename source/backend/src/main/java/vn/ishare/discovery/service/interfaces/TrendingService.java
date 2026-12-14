package vn.ishare.discovery.service.interfaces;
import org.jspecify.annotations.Nullable;
import vn.ishare.discovery.dto.response.*;
public interface TrendingService {
 CursorPage<PostCardView> posts(@Nullable String cursor);
 CursorPage<TrendingTopicView> topics(@Nullable String cursor);
 CursorPage<TrendingTagView> tags(@Nullable String cursor);
}
