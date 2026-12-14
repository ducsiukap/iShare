package vn.ishare.discovery.dto.response;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
/** Public card contract: no internal moderation/status/anonymous author identifiers. */
public record PostCardView(long id,String title,String excerpt,@Nullable PublicAuthorView author,
 Instant publishedAt,@Nullable String gradeLevel,@Nullable GroupLinkView group,List<TopicLinkView> topics,
 List<String> tags,long upvoteCount,long commentCount) {
 public PostCardView {topics=List.copyOf(topics);tags=List.copyOf(tags);}
}
