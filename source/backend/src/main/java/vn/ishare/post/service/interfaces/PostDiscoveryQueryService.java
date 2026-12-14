package vn.ishare.post.service.interfaces;
import java.time.Instant;import java.util.*;import org.jspecify.annotations.Nullable;
import vn.ishare.post.dto.internal.PostDiscoveryData.*;
public interface PostDiscoveryQueryService {
 @Nullable Long groupIdForPost(long postId);
 List<PostRow> seekSearchBrowseRows(SearchSeek seek,int limit);
 List<PostRow> seekFeedRows(FeedRange range,int limit);
 List<PostRow> findCardsByIds(List<Long> ids,@Nullable Long viewerId);
 List<PostActivity> loadPostTrendingActivities(Instant cutoff28d);
 List<WindowActivity> loadTaxonomyWindowActivities(Instant start,Instant now);
 List<SemanticCandidate> seekSemanticCandidates(float[] vector,int limit);
 List<SemanticCandidate> seekSemanticCandidates(float[] vector,@Nullable SemanticCursorKey after,int limit);
 List<PostRow> scanFullTextChunk(FeedRange range,int limit);
 List<PostRow> seekBrowseRows(BrowseFilter filter,@Nullable BrowseCursorKey cursor,int limit);
}
