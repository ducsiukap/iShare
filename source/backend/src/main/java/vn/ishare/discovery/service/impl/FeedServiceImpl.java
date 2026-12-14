package vn.ishare.discovery.service.impl;
import java.time.*;import java.util.*;
import org.jspecify.annotations.Nullable;import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.common.security.CurrentUser;import vn.ishare.common.exception.*;
import vn.ishare.discovery.enums.FeedTab;import vn.ishare.discovery.dto.request.FeedRequest;import vn.ishare.discovery.dto.response.*;
import vn.ishare.discovery.service.interfaces.FeedService;import vn.ishare.discovery.spi.*;
import vn.ishare.discovery.service.impl.DiscoveryCursorCodec.*;
import vn.ishare.post.dto.internal.PostDiscoveryData.*;
import vn.ishare.user.dto.internal.DiscoveryAuthor;import vn.ishare.group.dto.internal.DiscoveryGroupData;
@Service @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
public class FeedServiceImpl implements FeedService {
 private static final int PAGE=20,CHUNK=100;
 private final DiscoveryPostPort posts;private final DiscoveryUserPort users;private final DiscoveryGroupPort groups;private final DiscoveryTopicPort topics;
 private final FeedScopeResolver scopes;private final FeedEligibility eligibility;private final FeedPageMapper mapper;private final DiscoveryCursorCodec codec;private final Clock clock;
 public FeedServiceImpl(DiscoveryPostPort posts,DiscoveryUserPort users,DiscoveryGroupPort groups,DiscoveryTopicPort topics,
  FeedScopeResolver scopes,FeedEligibility eligibility,FeedPageMapper mapper,DiscoveryCursorCodec codec,Clock clock){
  this.posts=posts;this.users=users;this.groups=groups;this.topics=topics;this.scopes=scopes;this.eligibility=eligibility;this.mapper=mapper;this.codec=codec;this.clock=clock;
 }
 record Key(Instant time,long id) implements Comparable<Key>{
  public int compareTo(Key other){int c=time.compareTo(other.time);return c!=0?c:Long.compare(id,other.id);}
  static Key of(PostRow row){return new Key(row.publishedAt(),row.id());}
 }
 record Scan(List<PostRow> rows,Map<Long,DiscoveryAuthor> authors,Map<Long,DiscoveryGroupData> groups){}
 @Override public FeedPage read(@Nullable CurrentUser viewer,FeedRequest request){
  FeedTab tab=tab(request.tab());var scope=scopes.resolve(viewer,tab);
  int supplied=(request.cursor()!=null?1:0)+(request.after()!=null?1:0)+(request.prependCursor()!=null?1:0);
  if(supplied>1)throw bad();
  Key before=null,base=null,upper=new Key(clock.instant(),Long.MAX_VALUE),head=null;
  boolean prepend=request.after()!=null||request.prependCursor()!=null;
  if(request.cursor()!=null){var token=decode(request.cursor(),scope,tab,"TAIL");before=key(token.state(),"key");head=key(token.state(),"head");}
  if(request.after()!=null){base=key(decode(request.after(),scope,tab,"HEAD").state(),"key");head=base;}
  if(request.prependCursor()!=null){
   var token=decode(request.prependCursor(),scope,tab,"PREPEND");
   if(!scope.fingerprint().equals(token.state().get("scope")))throw new BusinessException(CommonErrorCode.CONFLICT,"Phạm vi bảng tin đã thay đổi, vui lòng tải lại");
   before=key(token.state(),"key");base=key(token.state(),"base");upper=key(token.state(),"upper");head=key(token.state(),"head");
  }else if(prepend){
   var raw=posts.seekFeedRows(FeedRange.initial(clock.instant()),1);
   if(!raw.isEmpty())upper=Key.of(raw.getFirst());
  }
  Scan scanned=scope.noRelation(tab)?new Scan(List.of(),Map.of(),Map.of()):scan(tab,scope,before,base,upper,PAGE+1);
  boolean more=scanned.rows().size()>PAGE;List<PostRow> page=scanned.rows().subList(0,Math.min(PAGE,scanned.rows().size()));
  if(head==null)head=page.isEmpty()?upper:Key.of(page.getFirst());
  else if(prepend&&!page.isEmpty()&&Key.of(page.getFirst()).compareTo(head)>0)head=Key.of(page.getFirst());
  String headToken=encode(tab,scope,"HEAD",Map.of("key",format(head)));
  String next=null,prependNext=null;
  if(more){
   var last=Key.of(page.getLast());
   if(prepend)prependNext=encode(tab,scope,"PREPEND",Map.of("key",format(last),"base",format(base),"upper",format(upper),"head",format(head),"scope",scope.fingerprint()));
   else next=encode(tab,scope,"TAIL",Map.of("key",format(last),"head",format(head)));
  }
  return new FeedPage(mapper.cards(page,scanned.authors(),scanned.groups()),headToken,next,prependNext,more,scope.fingerprint(),
   page.isEmpty()?(scope.noRelation(tab)?"NO_RELATION":"NO_MATCH"):null);
 }
 @Override public NewPostsHint hasNewer(@Nullable CurrentUser viewer,String rawTab,String after){
  var tab=tab(rawTab);var scope=scopes.resolve(viewer,tab);var base=key(decode(after,scope,tab,"HEAD").state(),"key");
  if(scope.noRelation(tab))return new NewPostsHint(false);
  return new NewPostsHint(!scan(tab,scope,null,base,new Key(clock.instant(),Long.MAX_VALUE),1).rows().isEmpty());
 }
 private Scan scan(FeedTab tab,FeedScopeResolver.FeedScope scope,@Nullable Key before,@Nullable Key after,Key upper,int needed){
  var selected=new ArrayList<PostRow>();var selectedAuthors=new HashMap<Long,DiscoveryAuthor>();var selectedGroups=new HashMap<Long,DiscoveryGroupData>();
  Key position=before;
  while(selected.size()<needed){
   var range=new FeedRange(upper.time(),position==null?null:position.time(),position==null?null:position.id(),after==null?null:after.time(),after==null?null:after.id(),null);
   var raw=posts.seekFeedRows(range,CHUNK);if(raw.isEmpty())break;
   var authorMap=users.findAuthors(raw.stream().map(PostRow::authorId).distinct().toList());
   var groupMap=groups.findGroupMeta(raw.stream().map(PostRow::groupId).filter(Objects::nonNull).distinct().toList());
   var topicMap=tab==FeedTab.FOLLOWING?topics.findTopicsForPosts(raw.stream().map(PostRow::id).toList()):Map.<Long,List<vn.ishare.topic.dto.internal.DiscoveryTaxonomy>>of();
   for(var row:raw){
    if(Key.of(row).compareTo(upper)>0)continue;
    Set<Long> assigned=new HashSet<>();topicMap.getOrDefault(row.id(),List.of()).forEach(t->assigned.add(t.id()));
    var author=authorMap.get(row.authorId());var group=row.groupId()==null?null:groupMap.get(row.groupId());
    if(eligibility.allowed(tab,row,scope,author,group,assigned,clock.instant())){
     selected.add(row);selectedAuthors.put(row.authorId(),author);if(group!=null)selectedGroups.put(group.id(),group);
     if(selected.size()==needed)break;
    }
   }
   Key last=Key.of(raw.getLast());if(position!=null&&last.compareTo(position)>=0)throw new IllegalStateException("Owner keyset did not advance");position=last;
   if(raw.size()<CHUNK)break;
  }
  return new Scan(selected,selectedAuthors,selectedGroups);
 }
 private CursorPayload decode(String token,FeedScopeResolver.FeedScope scope,FeedTab tab,String mode){return codec.decode(token,CursorKind.FEED,scope.viewerId(),tab.name(),mode);}
 private String encode(FeedTab tab,FeedScopeResolver.FeedScope scope,String mode,Map<String,String> state){return codec.encode(new CursorPayload(CursorKind.FEED,scope.viewerId(),tab.name(),mode,state,clock.instant()));}
 private static String format(Key key){return key.time()+"|"+key.id();}
 private static Key key(Map<String,String> state,String field){
  try{String[] pair=Objects.requireNonNull(state.get(field)).split("\\|",-1);if(pair.length!=2)throw bad();long id=Long.parseLong(pair[1]);if(id<1)throw bad();return new Key(Instant.parse(pair[0]),id);}
  catch(IllegalArgumentException|DateTimeException|NullPointerException ex){throw bad();}
 }
 private static FeedTab tab(String value){try{return FeedTab.valueOf(value.toUpperCase(Locale.ROOT));}catch(IllegalArgumentException|NullPointerException e){throw bad();}}
 private static BusinessException bad(){return new BusinessException(CommonErrorCode.BAD_REQUEST,"Tham số bảng tin không hợp lệ");}
}
