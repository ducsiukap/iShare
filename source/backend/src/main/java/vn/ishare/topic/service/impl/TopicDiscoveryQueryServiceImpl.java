package vn.ishare.topic.service.impl;
import java.util.*;import org.jspecify.annotations.Nullable;import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;
import vn.ishare.topic.dto.internal.DiscoveryTaxonomy;import vn.ishare.topic.service.interfaces.TopicDiscoveryQueryService;
@Service @Transactional(readOnly=true)
public class TopicDiscoveryQueryServiceImpl implements TopicDiscoveryQueryService {
 private final NamedParameterJdbcTemplate sql;
 public TopicDiscoveryQueryServiceImpl(NamedParameterJdbcTemplate sql){this.sql=sql;}
 public Map<Long,List<DiscoveryTaxonomy>> findTopicsForPosts(Collection<Long> ids){return assignments(ids,true);}
 public Map<Long,List<DiscoveryTaxonomy>> findTagsForPosts(Collection<Long> ids){return assignments(ids,false);}
 private Map<Long,List<DiscoveryTaxonomy>> assignments(Collection<Long> ids,boolean topic) {
  if(ids.isEmpty())return Map.of();bounded(ids);
  String query=topic?"SELECT x.post_id,t.id,t.name FROM post_topics x JOIN topics t ON t.id=x.topic_id WHERE t.deleted_at IS NULL":
   "SELECT x.post_id,t.id,t.name FROM post_tags x JOIN tags t ON t.id=x.tag_id WHERE t.status='ACTIVE'";
  Map<Long,List<DiscoveryTaxonomy>> result=new HashMap<>();
  sql.query(query+" AND x.post_id IN (:ids) ORDER BY t.id",Map.of("ids",ids),(org.springframework.jdbc.core.RowCallbackHandler)r->
   result.computeIfAbsent(r.getLong(1),k->new ArrayList<>()).add(new DiscoveryTaxonomy(r.getLong(2),r.getString(3))));
  result.replaceAll((id,rows)->List.copyOf(rows));return Map.copyOf(result);
 }
 public Map<Long,DiscoveryTaxonomy> findActiveTopics(Collection<Long> ids){return active(ids,true);}
 public Map<Long,DiscoveryTaxonomy> findActiveTags(Collection<Long> ids){return active(ids,false);}
 private Map<Long,DiscoveryTaxonomy> active(Collection<Long> ids,boolean topic){
  if(ids.isEmpty())return Map.of();bounded(ids);var result=new HashMap<Long,DiscoveryTaxonomy>();
  sql.query("SELECT id,name FROM "+(topic?"topics WHERE deleted_at IS NULL":"tags WHERE status='ACTIVE'")+" AND id IN (:ids)",
   Map.of("ids",ids),(org.springframework.jdbc.core.RowCallbackHandler)r->result.put(r.getLong(1),new DiscoveryTaxonomy(r.getLong(1),r.getString(2))));return Map.copyOf(result);
 }
 public Optional<DiscoveryTaxonomy> findTopicHeader(long id,@Nullable Long viewerId){return Optional.ofNullable(findActiveTopics(List.of(id)).get(id));}
 public List<DiscoveryTaxonomy> suggestTopics(String q,int limit){return suggest(q,limit,true);}
 public List<DiscoveryTaxonomy> suggestActiveTags(String q,int limit){return suggest(q,limit,false);}
 private List<DiscoveryTaxonomy> suggest(String q,int limit,boolean topic){
  if(q==null||q.isBlank())return List.of();if(limit<1||limit>20)throw new IllegalArgumentException("Invalid suggestion limit");
  String escaped=q.strip().replace("\\","\\\\").replace("%","\\%").replace("_","\\_");
  return sql.query("SELECT id,name FROM "+(topic?"topics WHERE deleted_at IS NULL":"tags WHERE status='ACTIVE'")+" "+
   """
    AND (unaccent(lower(name)) LIKE unaccent(lower(:q)) ESCAPE '\\' OR similarity(unaccent(lower(name)),unaccent(lower(:raw)))>0.3)
    ORDER BY CASE WHEN unaccent(lower(name))=unaccent(lower(:raw)) THEN 0
     WHEN unaccent(lower(name)) LIKE unaccent(lower(:prefix)) ESCAPE '\\' THEN 1
     WHEN unaccent(lower(name)) LIKE unaccent(lower(:q)) ESCAPE '\\' THEN 2 ELSE 3 END,
     similarity(unaccent(lower(name)),unaccent(lower(:raw))) DESC,name,id LIMIT :limit
    """,
   Map.of("q","%"+escaped+"%","prefix",escaped+"%","raw",q.strip(),"limit",limit),(r,n)->new DiscoveryTaxonomy(r.getLong(1),r.getString(2)));
 }
 private static void bounded(Collection<Long> ids){if(ids.size()>200)throw new IllegalArgumentException("Maximum 200 taxonomy IDs");}
}
