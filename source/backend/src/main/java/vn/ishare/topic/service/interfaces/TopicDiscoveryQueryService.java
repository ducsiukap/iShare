package vn.ishare.topic.service.interfaces;
import java.util.*;import org.jspecify.annotations.Nullable;import vn.ishare.topic.dto.internal.DiscoveryTaxonomy;
public interface TopicDiscoveryQueryService {
 Map<Long,List<DiscoveryTaxonomy>> findTopicsForPosts(Collection<Long> ids);
 Map<Long,List<DiscoveryTaxonomy>> findTagsForPosts(Collection<Long> ids);
 Map<Long,DiscoveryTaxonomy> findActiveTopics(Collection<Long> ids);
 Map<Long,DiscoveryTaxonomy> findActiveTags(Collection<Long> ids);
 Optional<DiscoveryTaxonomy> findTopicHeader(long id,@Nullable Long viewerId);
 List<DiscoveryTaxonomy> suggestTopics(String q,int limit);
 List<DiscoveryTaxonomy> suggestActiveTags(String q,int limit);
}
