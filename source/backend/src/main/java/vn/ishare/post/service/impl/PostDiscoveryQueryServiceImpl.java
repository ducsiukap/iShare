package vn.ishare.post.service.impl;
import java.sql.*;import java.time.Instant;import java.util.*;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.namedparam.*;import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.post.dto.internal.PostDiscoveryData.*;
import vn.ishare.post.service.interfaces.PostDiscoveryQueryService;
/** Reads only Post-owned tables. User/group/taxonomy eligibility stays with the caller's owner projections. */
@Service @Transactional(readOnly=true)
public class PostDiscoveryQueryServiceImpl implements PostDiscoveryQueryService {
 private final NamedParameterJdbcTemplate sql;
 public PostDiscoveryQueryServiceImpl(NamedParameterJdbcTemplate sql){this.sql=sql;}
 public @Nullable Long groupIdForPost(long id){
  return sql.query("SELECT group_id FROM posts WHERE id=:id",Map.of("id",id),(r,n)->r.getObject(1,Long.class)).stream().filter(Objects::nonNull).findFirst().orElse(null);
 }
 private static final String COUNTS="""
  SELECT p.*, (SELECT count(*) FROM upvotes u WHERE u.post_id=p.id) AS upvotes,
   (SELECT count(*) FROM comments c WHERE c.post_id=p.id AND c.deleted_at IS NULL
    AND c.mod_state='NORMAL' AND NOT c.is_removed_from_group) AS comments
  FROM posts p
  """;
 private static final String LIVE=" p.publish_state='PUBLISHED' AND NOT p.is_permanently_deleted AND NOT p.is_removed_from_group AND p.mod_state<>'HIDDEN' AND p.published_at IS NOT NULL ";
 public List<PostRow> seekFeedRows(FeedRange r,int limit){return scan(r,limit,false);}
 public List<PostRow> scanFullTextChunk(FeedRange r,int limit){return scan(r,limit,true);}
 private List<PostRow> scan(FeedRange r,int limit,boolean text){
  var args=new MapSqlParameterSource("asOf",Timestamp.from(r.asOf())).addValue("limit",cap(limit,100));
  String where=LIVE+" AND p.published_at<=:asOf";
  if(r.beforeTime()!=null){where+=" AND (p.published_at,p.id)<(:before,:beforeId)";args.addValue("before",Timestamp.from(r.beforeTime())).addValue("beforeId",r.beforeId());}
  if(r.afterTime()!=null){where+=" AND (p.published_at,p.id)>(:after,:afterId)";args.addValue("after",Timestamp.from(r.afterTime())).addValue("afterId",r.afterId());}
  if(text){
   if(r.query()==null||r.query().isBlank())return List.of();
   // Read text nodes, never JSON metadata; build OR from safely quoted PostgreSQL lexemes.
   where+=" " + """
    AND to_tsvector('simple',unaccent(coalesce(p.title,'')||' '||coalesce(
     (SELECT string_agg(node #>> '{}',' ') FROM jsonb_path_query(
      coalesce(p.content,'{}')::jsonb,'strict $.** ? (@.type == "text").text','{}'::jsonb,true) AS node),'')
    )) @@ to_tsquery('simple',(SELECT string_agg(quote_literal(lexeme),' | ')
      FROM unnest(tsvector_to_array(to_tsvector('simple',unaccent(:q)))) AS lexeme))
    """;
   args.addValue("q",r.query());
  }
  return sql.query(COUNTS+" WHERE "+where+" ORDER BY p.published_at DESC,p.id DESC LIMIT :limit",args,PostDiscoveryQueryServiceImpl::row);
 }
 public List<PostRow> findCardsByIds(List<Long> ids,@Nullable Long viewerId){
  if(ids.isEmpty())return List.of();if(ids.size()>200)throw new IllegalArgumentException("Maximum 200 card IDs");
  return sql.query(COUNTS+" WHERE p.id IN (:ids)",Map.of("ids",ids),PostDiscoveryQueryServiceImpl::row);
 }
 public List<PostActivity> loadPostTrendingActivities(Instant cutoff){
  return sql.query(COUNTS+" WHERE "+LIVE+" AND p.published_at>=:cutoff",
   Map.of("cutoff",Timestamp.from(cutoff)),(rs,n)->new PostActivity(rs.getLong("id"),rs.getTimestamp("published_at").toInstant(),rs.getLong("upvotes"),rs.getLong("comments")));
 }
 public List<WindowActivity> loadTaxonomyWindowActivities(Instant start,Instant now){
  return sql.query("""
   SELECT p.id,p.published_at,
    (SELECT count(*) FROM upvotes u WHERE u.post_id=p.id AND u.upvoted_at>=:start AND u.upvoted_at<=:now) AS upvotes,
    (SELECT count(*) FROM comments c WHERE c.post_id=p.id AND c.published_at>=:start AND c.published_at<=:now
     AND c.deleted_at IS NULL AND c.mod_state='NORMAL' AND NOT c.is_removed_from_group) AS comments
   FROM posts p WHERE
   """+LIVE+" AND p.published_at<=:now",
   Map.of("start",Timestamp.from(start),"now",Timestamp.from(now)),(rs,n)->new WindowActivity(rs.getLong("id"),rs.getTimestamp("published_at").toInstant(),rs.getLong("upvotes"),rs.getLong("comments")));
 }
 public List<SemanticCandidate> seekSemanticCandidates(float[] vector,int limit){
  return seekSemanticCandidates(vector,null,limit);
 }
 public List<SemanticCandidate> seekSemanticCandidates(float[] vector,@Nullable SemanticCursorKey after,int limit){
  if(vector.length!=1536)throw new IllegalArgumentException("Expected 1536-dimensional vector");
  var literal=new StringJoiner(",","[","]");for(float v:vector){if(!Float.isFinite(v))throw new IllegalArgumentException("Finite vector required");literal.add(Float.toString(v));}
  String score="1-(p.embedding <=> CAST(:vector AS vector))";
  String where=LIVE+" AND p.embedding IS NOT NULL AND p.embedding_text_version=p.text_version";
  var args=new MapSqlParameterSource("vector",literal.toString()).addValue("limit",cap(limit,120));
  if(after!=null){
   where+=" AND ("+score+"<:score OR ("+score+"=:score AND p.id<:id))";
   args.addValue("score",after.similarity()).addValue("id",after.postId());
  }
  return sql.query("SELECT p.id,"+score+" AS similarity FROM posts p WHERE "+where+" ORDER BY similarity DESC,p.id DESC LIMIT :limit",
   args,(rs,n)->new SemanticCandidate(rs.getLong(1),rs.getDouble(2)));
 }
 public List<PostRow> seekBrowseRows(BrowseFilter filter,@Nullable BrowseCursorKey cursor,int limit){
  var args=new MapSqlParameterSource("limit",cap(limit,100));String where=LIVE;
  if(filter.gradeLevel()!=null){where+=" AND p.grade_level=:grade";args.addValue("grade",filter.gradeLevel());}
  if(filter.since()!=null){where+=" AND p.published_at>=:since";args.addValue("since",Timestamp.from(filter.since()));}
  if(filter.postIds()!=null){if(filter.postIds().isEmpty())return List.of();where+=" AND p.id IN (:ids)";args.addValue("ids",filter.postIds());}
  if(cursor!=null){where+=" AND (p.published_at,p.id)<(:time,:id)";args.addValue("time",Timestamp.from(cursor.publishedAt())).addValue("id",cursor.id());}
  return sql.query(COUNTS+" WHERE "+where+" ORDER BY p.published_at DESC,p.id DESC LIMIT :limit",args,PostDiscoveryQueryServiceImpl::row);
 }
 public List<PostRow> seekSearchBrowseRows(SearchSeek seek,int limit){
  var args=new MapSqlParameterSource("now",Timestamp.from(seek.asOf())).addValue("limit",cap(limit,100));
  String base=COUNTS+" WHERE "+LIVE+" AND p.published_at<=:now";
  String where="";
  if(seek.time()!=null&&seek.id()!=null){args.addValue("time",Timestamp.from(seek.time())).addValue("id",seek.id());
   if(seek.top()){args.addValue("votes",seek.votes());where=" WHERE (r.upvotes,r.published_at,r.id)<(:votes,:time,:id)";}
   else where=" WHERE (r.published_at,r.id)<(:time,:id)";
  }
  return sql.query("SELECT r.* FROM ("+base+") r"+where+" ORDER BY "+(seek.top()?"r.upvotes DESC,":"")+"r.published_at DESC,r.id DESC LIMIT :limit",args,PostDiscoveryQueryServiceImpl::row);
 }
 private static int cap(int limit,int max){if(limit<1||limit>max)throw new IllegalArgumentException("Invalid query limit");return limit;}
 private static PostRow row(ResultSet r,int n)throws SQLException {
  return new PostRow(r.getLong("id"),r.getLong("author_id"),r.getObject("group_id",Long.class),Objects.requireNonNullElse(r.getString("title"),""),
   Objects.requireNonNullElse(r.getString("content"),""),r.getString("grade_level"),r.getTimestamp("published_at")==null?Instant.EPOCH:r.getTimestamp("published_at").toInstant(),
   r.getBoolean("is_anonymous"),r.getString("publish_state"),r.getString("mod_state"),r.getBoolean("is_removed_from_group"),r.getBoolean("is_permanently_deleted"),r.getLong("upvotes"),r.getLong("comments"));
 }
}
