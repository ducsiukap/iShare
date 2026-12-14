package vn.ishare.post.dto.internal;
import java.time.Instant;
import java.util.*;
import org.jspecify.annotations.Nullable;
/** Owner projections; raw state is internal and must be filtered before disclosure. */
public final class PostDiscoveryData {
 private PostDiscoveryData(){}
 public record FeedRange(Instant asOf,@Nullable Instant beforeTime,@Nullable Long beforeId,
  @Nullable Instant afterTime,@Nullable Long afterId,@Nullable String query) {
  public FeedRange {Objects.requireNonNull(asOf);if((beforeTime==null)!=(beforeId==null)||(afterTime==null)!=(afterId==null))throw new IllegalArgumentException("Complete keyset pair required");}
  public static FeedRange initial(Instant now){return new FeedRange(now,null,null,null,null,null);}
 }
 public record BrowseFilter(@Nullable String gradeLevel,@Nullable Instant since,@Nullable Set<Long> postIds) {
  public BrowseFilter {if(postIds!=null)postIds=Set.copyOf(postIds);}
 }
 public record SearchSeek(Instant asOf, boolean top, @Nullable Long votes, @Nullable Instant time, @Nullable Long id){}
 public record BrowseCursorKey(Instant publishedAt,long id){}
 public record PostRow(long id,long authorId,@Nullable Long groupId,String title,String content,
  @Nullable String gradeLevel,Instant publishedAt,boolean anonymous,String publishState,String modState,
  boolean removedFromGroup,boolean permanentlyDeleted,long upvoteCount,long commentCount){}
 public record PostActivity(long postId,Instant publishedAt,long upvotes,long comments){}
 public record WindowActivity(long postId,Instant publishedAt,long upvotes,long comments){}
 public record SemanticCandidate(long postId,double similarity){}
 public record SemanticCursorKey(double similarity,long postId){
  public SemanticCursorKey {if(!Double.isFinite(similarity)||postId<=0)throw new IllegalArgumentException("Invalid semantic key");}
 }
}
