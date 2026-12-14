package vn.ishare.workflow.adapter;
import java.util.*;import org.jspecify.annotations.Nullable;import vn.ishare.topic.dto.internal.DiscoveryTaxonomy;
import org.springframework.stereotype.Component;
import vn.ishare.discovery.spi.DiscoveryTopicPort;
import vn.ishare.topic.service.interfaces.TopicDiscoveryQueryService;
@Component
public class DiscoveryTopicAdapter implements DiscoveryTopicPort {
 private final TopicDiscoveryQueryService owner;
 public DiscoveryTopicAdapter(TopicDiscoveryQueryService owner){this.owner=owner;}
 public Map<Long,List<DiscoveryTaxonomy>> findTopicsForPosts(Collection<Long> ids){return owner.findTopicsForPosts(ids);}
public Map<Long,List<DiscoveryTaxonomy>> findTagsForPosts(Collection<Long> ids){return owner.findTagsForPosts(ids);}
public Map<Long,DiscoveryTaxonomy> findActiveTopics(Collection<Long> ids){return owner.findActiveTopics(ids);}
public Map<Long,DiscoveryTaxonomy> findActiveTags(Collection<Long> ids){return owner.findActiveTags(ids);}
public Optional<DiscoveryTaxonomy> findTopicHeader(long id,@Nullable Long viewerId){return owner.findTopicHeader(id,viewerId);}
public List<DiscoveryTaxonomy> suggestTopics(String q,int limit){return owner.suggestTopics(q,limit);}
public List<DiscoveryTaxonomy> suggestActiveTags(String q,int limit){return owner.suggestActiveTags(q,limit);}

}
