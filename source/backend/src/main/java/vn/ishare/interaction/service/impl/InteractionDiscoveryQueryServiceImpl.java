package vn.ishare.interaction.service.impl;
import java.util.*;import java.time.Instant;import java.sql.Timestamp;import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.namedparam.*;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;
import vn.ishare.interaction.dto.internal.DiscoveryFollowingScope;import vn.ishare.interaction.service.interfaces.InteractionDiscoveryQueryService;
@Service @Transactional(readOnly=true)
public class InteractionDiscoveryQueryServiceImpl implements InteractionDiscoveryQueryService {
 private final NamedParameterJdbcTemplate sql;
 public InteractionDiscoveryQueryServiceImpl(NamedParameterJdbcTemplate sql){this.sql=sql;}
 public DiscoveryFollowingScope findFollowingScope(long id){
  Set<Long> users=new HashSet<>(),topics=new HashSet<>();
  sql.query("SELECT followed_user_id,topic_id FROM follows WHERE follower_id=:id",Map.of("id",id),(org.springframework.jdbc.core.RowCallbackHandler)r->{
   Long u=r.getObject(1,Long.class),t=r.getObject(2,Long.class);if(u!=null)users.add(u);if(t!=null)topics.add(t);
  });return new DiscoveryFollowingScope(users,topics);
 }
 public Map<Long,Long> countActiveBookmarksByPostIds(Collection<Long> ids,@Nullable Instant since){
  return countActiveBookmarksByPostIds(ids,since,null);
 }
 public Map<Long,Long> countActiveBookmarksByPostIds(Collection<Long> ids,@Nullable Instant since,@Nullable Instant until){
  if(ids.isEmpty())return Map.of();if(ids.size()>200)throw new IllegalArgumentException("Maximum 200 post IDs");
  var args=new MapSqlParameterSource("ids",ids);String query="SELECT post_id,count(*) FROM bookmarks WHERE post_id IN (:ids)";
  if(since!=null){query+=" AND saved_at>=:since";args.addValue("since",Timestamp.from(since));}
  if(until!=null){query+=" AND saved_at<=:until";args.addValue("until",Timestamp.from(until));}
  var result=new HashMap<Long,Long>();sql.query(query+" GROUP BY post_id",args,(org.springframework.jdbc.core.RowCallbackHandler)r->result.put(r.getLong(1),r.getLong(2)));return Map.copyOf(result);
 }
}
