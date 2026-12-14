package vn.ishare.workflow.adapter;
import java.time.Instant;import java.util.*;import org.jspecify.annotations.Nullable;import vn.ishare.post.dto.internal.PostDiscoveryData.*;
import org.springframework.stereotype.Component;
import vn.ishare.discovery.spi.DiscoveryPostPort;
import vn.ishare.post.service.interfaces.PostDiscoveryQueryService;
@Component
public class DiscoveryPostAdapter implements DiscoveryPostPort {
 private final PostDiscoveryQueryService owner;
 public DiscoveryPostAdapter(PostDiscoveryQueryService owner){this.owner=owner;}
 public List<PostRow> seekSearchBrowseRows(SearchSeek seek,int limit){return owner.seekSearchBrowseRows(seek,limit);}
 public List<PostRow> seekFeedRows(FeedRange range,int limit){return owner.seekFeedRows(range,limit);}
public List<PostRow> findCardsByIds(List<Long> ids,@Nullable Long viewerId){return owner.findCardsByIds(ids,viewerId);}
public List<PostActivity> loadPostTrendingActivities(Instant cutoff28d){return owner.loadPostTrendingActivities(cutoff28d);}
public List<WindowActivity> loadTaxonomyWindowActivities(Instant start,Instant now){return owner.loadTaxonomyWindowActivities(start,now);}
public List<SemanticCandidate> seekSemanticCandidates(float[] vector,int limit){return owner.seekSemanticCandidates(vector,limit);}
 public List<SemanticCandidate> seekSemanticCandidates(float[] vector,@Nullable SemanticCursorKey after,int limit){return owner.seekSemanticCandidates(vector,after,limit);}
public List<PostRow> scanFullTextChunk(FeedRange range,int limit){return owner.scanFullTextChunk(range,limit);}
public List<PostRow> seekBrowseRows(BrowseFilter filter,@Nullable BrowseCursorKey cursor,int limit){return owner.seekBrowseRows(filter,cursor,limit);}
 public @Nullable Long groupIdForPost(long postId){return owner.groupIdForPost(postId);}
}
