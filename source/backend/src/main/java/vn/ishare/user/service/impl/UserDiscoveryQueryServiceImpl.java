package vn.ishare.user.service.impl;
import java.util.*;import java.time.Clock;import java.sql.Timestamp;
import org.springframework.jdbc.core.namedparam.*;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;
import vn.ishare.user.dto.internal.DiscoveryAuthor;import vn.ishare.user.service.interfaces.UserDiscoveryQueryService;
@Service @Transactional(readOnly=true)
public class UserDiscoveryQueryServiceImpl implements UserDiscoveryQueryService {
 private final NamedParameterJdbcTemplate sql;private final Clock clock;
 public UserDiscoveryQueryServiceImpl(NamedParameterJdbcTemplate sql,Clock clock){this.sql=sql;this.clock=clock;}
 public Map<Long,DiscoveryAuthor> findAuthors(Collection<Long> ids){
  if(ids.isEmpty())return Map.of();if(ids.size()>200)throw new IllegalArgumentException("Maximum 200 author IDs");
  var result=new HashMap<Long,DiscoveryAuthor>();
  sql.query("""
   SELECT u.id,u.status,u.username,u.display_name,p.avatar,
    coalesce(w.warning_count>=5 AND w.probation_ends_at>:now,false) AS heavy
   FROM users u LEFT JOIN profiles p ON p.user_id=u.id
   LEFT JOIN user_warning_statuses w ON w.user_id=u.id WHERE u.id IN (:ids)
   """,new MapSqlParameterSource("ids",ids).addValue("now",Timestamp.from(clock.instant())),
   (org.springframework.jdbc.core.RowCallbackHandler)r->result.put(r.getLong(1),new DiscoveryAuthor(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getBoolean(6))));
  return Map.copyOf(result);
 }
}
