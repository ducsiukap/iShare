package vn.ishare.discovery.spi;
import java.time.Instant;import java.util.*;import org.jspecify.annotations.Nullable;import vn.ishare.post.dto.internal.PostDiscoveryData.*;
/** Internal candidate projections, not a public authorization surface. */
public interface DiscoveryPostPort {
 List<PostRow> seekSearchBrowseRows(SearchSeek seek,int limit);
 List<PostRow> seekFeedRows(FeedRange range,int limit);
 List<PostRow> findCardsByIds(List<Long> ids,@Nullable Long viewerId);
 List<PostActivity> loadPostTrendingActivities(Instant cutoff28d);
 List<WindowActivity> loadTaxonomyWindowActivities(Instant start,Instant now);
 List<SemanticCandidate> seekSemanticCandidates(float[] vector,int limit);
 /** A scan page, not the final Top-120; callers must apply visibility/business filters before capping. */
 List<SemanticCandidate> seekSemanticCandidates(float[] vector,@Nullable SemanticCursorKey after,int limit);
 List<PostRow> scanFullTextChunk(FeedRange range,int limit);
 List<PostRow> seekBrowseRows(BrowseFilter filter,@Nullable BrowseCursorKey cursor,int limit);
 @Nullable Long groupIdForPost(long postId);
}
