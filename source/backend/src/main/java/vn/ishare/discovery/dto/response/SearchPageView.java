package vn.ishare.discovery.dto.response;
import java.util.List;import org.jspecify.annotations.Nullable;
public record SearchPageView(List<PostCardView> items,@Nullable SuggestResult secondary,@Nullable String nextCursor,boolean capReached,int loadedCount,@Nullable TopicHeaderView activeTopic) {public SearchPageView {items=List.copyOf(items);}}
