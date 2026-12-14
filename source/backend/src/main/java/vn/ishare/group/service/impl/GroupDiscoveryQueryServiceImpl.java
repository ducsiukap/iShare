package vn.ishare.group.service.impl;
import java.util.*;import org.jspecify.annotations.Nullable;import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;
import vn.ishare.group.dto.internal.DiscoveryGroupData;import vn.ishare.group.service.interfaces.GroupDiscoveryQueryService;
@Service @Transactional(readOnly=true)
public class GroupDiscoveryQueryServiceImpl implements GroupDiscoveryQueryService {
 private final NamedParameterJdbcTemplate sql;
 public GroupDiscoveryQueryServiceImpl(NamedParameterJdbcTemplate sql){this.sql=sql;}
 public Set<Long> findCurrentJoinedGroupIds(long id){return Set.copyOf(sql.queryForList("SELECT group_id FROM group_members WHERE user_id=:id AND left_at IS NULL",Map.of("id",id),Long.class));}
 public Map<Long,DiscoveryGroupData> findGroupMeta(Collection<Long> ids){
  if(ids.isEmpty())return Map.of();if(ids.size()>200)throw new IllegalArgumentException("Maximum 200 group IDs");
  var result=new LinkedHashMap<Long,DiscoveryGroupData>();
  sql.query("SELECT id,name,privacy,mod_state,is_deleted FROM groups WHERE id IN (:ids)",Map.of("ids",ids),
   (org.springframework.jdbc.core.RowCallbackHandler)r->result.put(r.getLong(1),new DiscoveryGroupData(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),r.getBoolean(5))));return Map.copyOf(result);
 }
 public List<DiscoveryGroupData> suggestVisibleGroups(@Nullable Long viewerId,String q,int limit){
  if(q==null||q.isBlank())return List.of();if(limit<1||limit>20)throw new IllegalArgumentException("Invalid limit");
  String escaped=q.strip().replace("\\","\\\\").replace("%","\\%").replace("_","\\_");
  return sql.query("""
   SELECT g.id,g.name,g.privacy,g.mod_state,g.is_deleted FROM groups g
   WHERE NOT g.is_deleted AND g.mod_state<>'HIDDEN'
    AND (g.privacy='PUBLIC' OR EXISTS(SELECT 1 FROM group_members m WHERE m.group_id=g.id AND m.user_id=:viewer AND m.left_at IS NULL))
    AND (unaccent(lower(g.name)) LIKE unaccent(lower(:q)) ESCAPE '\\' OR similarity(unaccent(lower(g.name)),unaccent(lower(:raw)))>0.3)
   ORDER BY CASE WHEN unaccent(lower(g.name))=unaccent(lower(:raw)) THEN 0
    WHEN unaccent(lower(g.name)) LIKE unaccent(lower(:prefix)) ESCAPE '\\' THEN 1
    WHEN unaccent(lower(g.name)) LIKE unaccent(lower(:q)) ESCAPE '\\' THEN 2 ELSE 3 END,
    similarity(unaccent(lower(g.name)),unaccent(lower(:raw))) DESC,g.name,g.id LIMIT :limit
   """,new MapSqlParameterSource("viewer",viewerId).addValue("q","%"+escaped+"%").addValue("prefix",escaped+"%").addValue("raw",q.strip()).addValue("limit",limit),
   (r,n)->new DiscoveryGroupData(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),r.getBoolean(5)));
 }
}
