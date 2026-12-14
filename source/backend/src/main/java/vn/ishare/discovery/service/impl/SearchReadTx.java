package vn.ishare.discovery.service.impl;
import java.time.*;import java.nio.charset.StandardCharsets;import java.security.*;import java.util.*;
import org.jspecify.annotations.Nullable;import org.springframework.stereotype.Component;import org.springframework.transaction.annotation.*;
import vn.ishare.common.security.CurrentUser;import vn.ishare.common.exception.*;
import vn.ishare.discovery.dto.request.SearchPostsRequest;import vn.ishare.discovery.dto.response.*;import vn.ishare.discovery.enums.*;import vn.ishare.discovery.spi.*;import vn.ishare.discovery.service.interfaces.EntitySuggestService;
import vn.ishare.discovery.service.impl.DiscoveryCursorCodec.*;
import vn.ishare.post.dto.internal.PostDiscoveryData.*;import vn.ishare.post.text.PostContentTextExtractor;
/** Snapshot read boundary. All owner reads share this repeatable-read transaction. */
@Component @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
public class SearchReadTx {
 private static final int PAGE=15,CAP=120,CHUNK=100;
 private final DiscoveryPostPort posts;private final DiscoveryTopicPort topics;private final TrendingProjectionReader projection;private final FeedPageMapper mapper;
 private final SearchScopeResolver scopes;private final EntitySuggestService suggestions;private final DiscoveryCursorCodec codec;private final Clock clock;
 public SearchReadTx(DiscoveryPostPort posts,DiscoveryTopicPort topics,TrendingProjectionReader projection,FeedPageMapper mapper,SearchScopeResolver scopes,EntitySuggestService suggestions,DiscoveryCursorCodec codec,Clock clock){this.posts=posts;this.topics=topics;this.projection=projection;this.mapper=mapper;this.scopes=scopes;this.suggestions=suggestions;this.codec=codec;this.clock=clock;}
 private record Candidate(PostRow row,double relevance,boolean heavy){}
 private record Eligible(Map<Long,Candidate> rows,TrendingProjectionReader.Batch batch){}
 public SearchPageView firstPage(@Nullable CurrentUser actor,SearchPostsRequest r,@Nullable float[] vector){
  Instant now=clock.instant();var scope=scopes.resolve(actor,r,now);
  if(r.q().isEmpty())return browse(actor,r,scope,now,null,0,now);
  var selected=candidates(r,scope,now,vector);
  if(vector!=null&&selected.isEmpty()){
   // The query may have an embedding while the eligible posts have no current embeddings.
   selected=candidates(r,scope,now,null);
  }
  double min=selected.stream().mapToDouble(c->raw(c.row())).min().orElse(0),max=selected.stream().mapToDouble(c->raw(c.row())).max().orElse(0);
  Comparator<Candidate> tie=Comparator.comparing((Candidate c)->c.row().publishedAt()).thenComparingLong(c->c.row().id()).reversed();
  Comparator<Candidate> order=switch(r.sort()){
   case NEWEST->tie;
   case TOP->Comparator.comparingLong((Candidate c)->c.row().upvoteCount()).reversed().thenComparing(tie);
   case RELEVANCE->Comparator.comparingDouble((Candidate c)->SearchRanking.finalScore(c.relevance(),SearchRanking.normalize(raw(c.row()),min,max),c.heavy(),r.sort())).reversed().thenComparing(Comparator.comparingDouble(Candidate::relevance).reversed()).thenComparing(tie);
  };
  var ids=selected.stream().sorted(order).map(c->c.row().id()).toList();
  return keyword(actor,r,scope,ids,0,0,now,suggestions.findSecondary(actor,r.q()));
 }
 public SearchPageView nextPage(@Nullable CurrentUser actor,SearchPostsRequest r){
  var payload=codec.decode(r.cursor(),CursorKind.SEARCH,actor==null?null:actor.userId(),"SEARCH",r.q().isEmpty()?"BROWSE":"KEYWORD");
  var state=payload.state();if(!fingerprint(r).equals(state.get("filter")))throw bad();
  try{
   Instant asOf=Instant.parse(state.get("asOf"));var scope=scopes.resolve(actor,r,asOf);int loaded=Integer.parseInt(state.get("loaded"));
   if(loaded<0)throw bad();
   if(r.q().isEmpty()){
    var key=new SearchSeek(asOf,r.sort()==SearchSort.TOP,Long.parseLong(state.get("votes")),Instant.parse(state.get("time")),Long.parseLong(state.get("id")));
    return browse(actor,r,scope,asOf,key,loaded,payload.issuedAt());
   }
   var ids=state.get("ids").isEmpty()?List.<Long>of():Arrays.stream(state.get("ids").split(",")).map(Long::parseLong).toList();int offset=Integer.parseInt(state.get("offset"));
   if(ids.size()>CAP||offset<0||offset>ids.size()||loaded>CAP||new HashSet<>(ids).size()!=ids.size())throw bad();
   return keyword(actor,r,scope,ids,offset,loaded,payload.issuedAt(),null);
  }catch(IllegalArgumentException|DateTimeException|NullPointerException ex){throw bad();}
 }
 private List<Candidate> candidates(SearchPostsRequest r,SearchScopeResolver.Scope scope,Instant now,@Nullable float[] vector){
  Comparator<Candidate> weakest=Comparator.comparingDouble(Candidate::relevance).thenComparing(c->c.row().publishedAt()).thenComparingLong(c->c.row().id());
  var best=new PriorityQueue<Candidate>(CAP,weakest);SemanticCursorKey semanticKey=null;Instant beforeTime=null;Long beforeId=null;
  while(true){
   List<Long> ids;List<PostRow> raw;Map<Long,Double> scores=new HashMap<>();boolean eof;
   if(vector!=null){
    var page=posts.seekSemanticCandidates(vector,semanticKey,CAP);if(page.isEmpty())break;
    ids=page.stream().map(SemanticCandidate::postId).toList();page.forEach(c->scores.put(c.postId(),SearchRanking.semantic(c.similarity())));
    var last=page.getLast();semanticKey=new SemanticCursorKey(last.similarity(),last.postId());eof=page.size()<CAP;
   }else{
    raw=posts.scanFullTextChunk(new FeedRange(now,beforeTime,beforeId,null,null,r.q()),CHUNK);if(raw.isEmpty())break;
    ids=raw.stream().map(PostRow::id).toList();var last=raw.getLast();beforeTime=last.publishedAt();beforeId=last.id();eof=raw.size()<CHUNK;
   }
   var eligible=eligible(ids,r,scope,now);
   for(long id:ids){var c=eligible.rows().get(id);if(c==null)continue;
    double rel=vector==null?SearchRanking.fullText(r.q(),c.row().title(),PostContentTextExtractor.extractPlainText(c.row().content())):scores.getOrDefault(id,0.0);
    if(vector==null&&rel<=0)continue;c=new Candidate(c.row(),rel,c.heavy());
    if(best.size()<CAP)best.add(c);else if(weakest.compare(c,best.peek())>0){best.remove();best.add(c);}
   }
   // Semantic results already descend by relevance. Full-text pages descend by publish key and must finish scanning.
   if(eof||vector!=null&&best.size()==CAP)break;
  }
  return List.copyOf(best);
 }
 private Eligible eligible(List<Long> ids,SearchPostsRequest r,SearchScopeResolver.Scope scope,Instant now){
  if(ids.isEmpty())return new Eligible(Map.of(),new TrendingProjectionReader.Batch(Map.of(),Map.of(),Map.of()));
  var batch=projection.load(ids);var topicMap=topics.findTopicsForPosts(ids);var tagMap=topics.findTagsForPosts(ids);var result=new HashMap<Long,Candidate>();
  for(long id:ids){var row=batch.rows().get(id);if(row==null)continue;
   if(scopes.allowed(row,batch,scope,r,topicMap.getOrDefault(id,List.of()),tagMap.getOrDefault(id,List.of()),now))result.put(id,new Candidate(row,0,batch.authors().get(row.authorId()).isHeavyWarning()));
  }
  return new Eligible(Map.copyOf(result),batch);
 }
 private SearchPageView keyword(@Nullable CurrentUser actor,SearchPostsRequest r,SearchScopeResolver.Scope scope,List<Long> ids,int offset,int loaded,Instant issued,@Nullable SuggestResult secondary){
  var available=eligible(ids,r,scope,clock.instant());var rows=new ArrayList<PostRow>();int next=offset;
  while(next<ids.size()&&rows.size()<PAGE){var candidate=available.rows().get(ids.get(next++));if(candidate!=null)rows.add(candidate.row());}
  while(next<ids.size()&&!available.rows().containsKey(ids.get(next)))next++;
  int delivered=loaded+rows.size();String cursor=null;
  if(next<ids.size())cursor=encode(r,scope,"KEYWORD",Map.of("ids",join(ids),"offset",String.valueOf(next),"loaded",String.valueOf(delivered),"asOf",issued.toString()),issued);
  return new SearchPageView(cards(rows,available.batch()),secondary,cursor,ids.size()==CAP,delivered,null);
 }
 private SearchPageView browse(@Nullable CurrentUser actor,SearchPostsRequest r,SearchScopeResolver.Scope scope,Instant asOf,@Nullable SearchSeek key,int loaded,Instant issued){
  var rows=new ArrayList<PostRow>();var authors=new HashMap<Long,vn.ishare.user.dto.internal.DiscoveryAuthor>();var groups=new HashMap<Long,vn.ishare.group.dto.internal.DiscoveryGroupData>();SearchSeek position=key;
  while(rows.size()<PAGE+1){
   var seek=position==null?new SearchSeek(asOf,r.sort()==SearchSort.TOP,null,null,null):position;var raw=posts.seekSearchBrowseRows(seek,CHUNK);if(raw.isEmpty())break;
   var available=eligible(raw.stream().map(PostRow::id).toList(),r,scope,clock.instant());authors.putAll(available.batch().authors());groups.putAll(available.batch().groups());
   for(var row:raw)if(available.rows().containsKey(row.id())){rows.add(row);if(rows.size()==PAGE+1)break;}
   var last=raw.getLast();position=new SearchSeek(asOf,r.sort()==SearchSort.TOP,last.upvoteCount(),last.publishedAt(),last.id());if(raw.size()<CHUNK)break;
  }
  boolean more=rows.size()>PAGE;if(more)rows.removeLast();String cursor=null;
  if(more){var last=rows.getLast();cursor=encode(r,scope,"BROWSE",Map.of("asOf",asOf.toString(),"votes",String.valueOf(last.upvoteCount()),"time",last.publishedAt().toString(),"id",String.valueOf(last.id()),"loaded",String.valueOf(loaded+rows.size())),issued);}
  TopicHeaderView header=null;if(key==null&&r.topicId()!=null){var topic=topics.findTopicHeader(r.topicId(),scope.viewerId()).orElse(null);if(topic!=null)header=new TopicHeaderView(topic.id(),topic.name(),scope.topics().contains(topic.id()));}
  var indexed=new HashMap<Long,PostRow>();rows.forEach(row->indexed.put(row.id(),row));
  return new SearchPageView(cards(rows,new TrendingProjectionReader.Batch(indexed,authors,groups)),null,cursor,false,loaded+rows.size(),header);
 }
 private List<PostCardView> cards(List<PostRow> rows,TrendingProjectionReader.Batch batch){
  var result=mapper.cards(rows,batch.authors(),batch.groups());var byId=new HashMap<Long,PostRow>();rows.forEach(r->byId.put(r.id(),r));
  return result.stream().map(c->new PostCardView(c.id(),c.title(),SearchRanking.excerpt(PostContentTextExtractor.extractPlainText(byId.get(c.id()).content())),c.author(),c.publishedAt(),c.gradeLevel(),c.group(),c.topics(),c.tags(),c.upvoteCount(),c.commentCount())).toList();
 }
 private String encode(SearchPostsRequest r,SearchScopeResolver.Scope scope,String mode,Map<String,String> values,Instant issued){var state=new HashMap<>(values);state.put("filter",fingerprint(r));return codec.encode(new CursorPayload(CursorKind.SEARCH,scope.viewerId(),"SEARCH",mode,state,issued));}
 private static String fingerprint(SearchPostsRequest r){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((r.q()+"|"+r.topicId()+"|"+r.tag()+"|"+r.time()+"|"+r.following()+"|"+r.sort()).getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}}
 private static double raw(PostRow row){return SearchRanking.engagement(row.upvoteCount(),row.commentCount());}
 private static String join(List<Long> ids){return ids.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));}
 private static BusinessException bad(){return new BusinessException(CommonErrorCode.BAD_REQUEST,"Con trỏ tìm kiếm không hợp lệ");}
}
