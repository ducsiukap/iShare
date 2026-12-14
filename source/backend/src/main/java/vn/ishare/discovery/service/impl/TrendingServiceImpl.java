package vn.ishare.discovery.service.impl;
import java.time.*;
import java.util.*;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.discovery.dto.response.*;
import vn.ishare.discovery.repository.*;
import vn.ishare.discovery.spi.*;
import vn.ishare.discovery.service.interfaces.TrendingService;
import vn.ishare.discovery.service.impl.TrendingSnapshotCache.*;
import vn.ishare.discovery.service.impl.DiscoveryCursorCodec.*;
import vn.ishare.common.exception.*;
/** Snapshot order is frozen; access checks and display labels are read again for every page. */
@Service @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
public class TrendingServiceImpl implements TrendingService {
 private final TrendingSnapshotCache cache;private final DiscoveryCursorCodec codec;private final Clock clock;
 private final TrendingProjectionReader reader;private final DiscoveryTopicPort taxonomy;
 private final PostTrendingStatRepository postStats;private final TopicTrendingStatRepository topicStats;private final TagTrendingStatRepository tagStats;private final TrendingScoreCalculator math;
 public TrendingServiceImpl(TrendingSnapshotCache cache,DiscoveryCursorCodec codec,Clock clock,TrendingProjectionReader reader,DiscoveryTopicPort taxonomy,PostTrendingStatRepository postStats,TopicTrendingStatRepository topicStats,TagTrendingStatRepository tagStats,TrendingScoreCalculator math){
  this.cache=cache;this.codec=codec;this.clock=clock;this.reader=reader;this.taxonomy=taxonomy;this.postStats=postStats;this.topicStats=topicStats;this.tagStats=tagStats;this.math=math;
 }
 private record Position(Snapshot snapshot,int offset,int displayed){}
 private Position position(Kind kind,@Nullable String cursor){
  if(cursor==null)return new Position(cache.seedIfAbsent(kind,()->cold(kind)),0,0);
  var payload=codec.decode(cursor,CursorKind.TRENDING,null,kind.name(),"PAGE");
  try{
   int offset=Integer.parseInt(payload.state().get("offset")),displayed=Integer.parseInt(payload.state().get("displayed"));
   var snapshot=cache.find(kind,payload.state().get("run")).orElseThrow(()->new BusinessException(CommonErrorCode.CONFLICT,"Danh sách thịnh hành đã cập nhật, vui lòng tải lại"));
   if(offset<0||offset>snapshot.entries().size()||displayed<0||displayed>offset)throw new IllegalArgumentException();
   return new Position(snapshot,offset,displayed);
  }catch(IllegalArgumentException|NullPointerException ex){throw new BusinessException(CommonErrorCode.BAD_REQUEST,"Con trỏ phân trang không hợp lệ");}
 }
 private @Nullable String next(Kind kind,Position p,int offset,int displayed){
  if(offset>=p.snapshot().entries().size())return null;
  return codec.encode(new CursorPayload(CursorKind.TRENDING,null,kind.name(),"PAGE",Map.of("run",p.snapshot().id(),"offset",Integer.toString(offset),"displayed",Integer.toString(displayed)),clock.instant()));
 }
 public CursorPage<PostCardView> posts(@Nullable String cursor){
  var p=position(Kind.POST,cursor);var entries=p.snapshot().entries();var selected=new ArrayList<Long>();
  int scan=p.offset(),nextOffset=entries.size();Instant now=clock.instant();Map<Long,PostCardView> cards=new HashMap<>();
  while(scan<entries.size()&&selected.size()<21){
   int end=Math.min(scan+200,entries.size());var ids=entries.subList(scan,end).stream().map(Entry::id).toList();var batch=reader.load(ids);var visible=new ArrayList<Long>();
   for(int i=scan;i<end;i++)if(reader.visible(batch,entries.get(i).id(),now,true)){
    if(selected.size()==20){nextOffset=i;selected.add(entries.get(i).id());break;}
    selected.add(entries.get(i).id());visible.add(entries.get(i).id());
   }
   cards.putAll(reader.cards(batch,visible));scan=end;
  }
  var output=selected.stream().limit(20).map(cards::get).toList();
  return new CursorPage<>(output,next(Kind.POST,p,nextOffset,p.displayed()+output.size()));
 }
 private record TaxPage(List<Entry> entries,@Nullable String nextCursor,int rankStart){}
 private TaxPage taxonomy(Kind kind,@Nullable String cursor){
  var p=position(kind,cursor);var entries=p.snapshot().entries();var selected=new ArrayList<Entry>();int nextOffset=entries.size(),scan=p.offset();
  while(scan<entries.size()&&selected.size()<21){
   int end=Math.min(scan+200,entries.size());var ids=entries.subList(scan,end).stream().map(Entry::id).toList();
   var live=kind==Kind.TOPIC?taxonomy.findActiveTopics(ids):taxonomy.findActiveTags(ids);
   for(int i=scan;i<end;i++){var entry=entries.get(i);var current=live.get(entry.id());if(current==null||entry.score()<=0)continue;
    if(selected.size()==20){nextOffset=i;selected.add(entry);break;}
    selected.add(new Entry(entry.id(),entry.score(),entry.newPostCount(),current.name(),entry.publishedAt()));
   }scan=end;
  }
  var page=selected.stream().limit(20).toList();return new TaxPage(page,next(kind,p,nextOffset,p.displayed()+page.size()),p.displayed());
 }
 public CursorPage<TrendingTopicView> topics(@Nullable String cursor){
  var page=taxonomy(Kind.TOPIC,cursor);var result=new ArrayList<TrendingTopicView>();int rank=page.rankStart();
  for(var e:page.entries())result.add(new TrendingTopicView(e.id(),e.name(),++rank,Math.toIntExact((long)e.score()),e.newPostCount()));
  return new CursorPage<>(result,page.nextCursor());
 }
 public CursorPage<TrendingTagView> tags(@Nullable String cursor){
  var page=taxonomy(Kind.TAG,cursor);var result=new ArrayList<TrendingTagView>();int rank=page.rankStart();
  for(var e:page.entries())result.add(new TrendingTagView(e.id(),e.name(),++rank,Math.toIntExact((long)e.score()),e.newPostCount()));
  return new CursorPage<>(result,page.nextCursor());
 }
 private Snapshot cold(Kind kind){
  var entries=new ArrayList<Entry>();Instant computed=Instant.EPOCH;
  if(kind==Kind.POST){
   var stats=postStats.findAll();
   for(int start=0;start<stats.size();start+=200){
    var page=stats.subList(start,Math.min(start+200,stats.size()));var batch=reader.load(page.stream().map(s->s.getId()).toList());
    for(var stat:page){var row=batch.rows().get(stat.getId());if(row!=null)entries.add(new Entry(stat.getId(),stat.getScore(),0,"",row.publishedAt()));if(stat.getComputedAt().isAfter(computed))computed=stat.getComputedAt();}
   }
   entries.sort(Comparator.comparingDouble(Entry::score).reversed().thenComparing(Entry::publishedAt,Comparator.reverseOrder()).thenComparing(Entry::id,Comparator.reverseOrder()));
  }else{
   if(kind==Kind.TOPIC){for(var s:topicStats.findAll()){entries.add(new Entry(s.getId(),s.getScore(),s.getNewPostCount(),"",Instant.EPOCH));if(s.getComputedAt().isAfter(computed))computed=s.getComputedAt();}}
   else {for(var s:tagStats.findAll()){entries.add(new Entry(s.getId(),s.getScore(),s.getNewPostCount(),"",Instant.EPOCH));if(s.getComputedAt().isAfter(computed))computed=s.getComputedAt();}}
   var named=new ArrayList<Entry>();
   for(int start=0;start<entries.size();start+=200){var page=entries.subList(start,Math.min(start+200,entries.size()));var ids=page.stream().map(Entry::id).toList();var live=kind==Kind.TOPIC?taxonomy.findActiveTopics(ids):taxonomy.findActiveTags(ids);
    for(var e:page)if(live.containsKey(e.id()))named.add(new Entry(e.id(),e.score(),e.newPostCount(),live.get(e.id()).name(),Instant.EPOCH));}
   entries=named;entries.sort((a,b)->{int c=Double.compare(b.score(),a.score());if(c==0)c=Integer.compare(b.newPostCount(),a.newPostCount());if(c==0)c=math.compareNames(a.name(),b.name());if(c==0)c=Long.compare(a.id(),b.id());return c;});
  }
  return new Snapshot("",computed,entries);
 }
}
