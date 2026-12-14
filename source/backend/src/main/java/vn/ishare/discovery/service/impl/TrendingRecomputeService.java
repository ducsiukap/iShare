package vn.ishare.discovery.service.impl;
import java.time.*;
import java.util.*;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.*;
import vn.ishare.discovery.entity.*;
import vn.ishare.discovery.repository.*;
import vn.ishare.discovery.spi.*;
import vn.ishare.discovery.service.impl.TrendingSnapshotCache.*;
import vn.ishare.post.entity.Post;
import vn.ishare.topic.entity.Topic;
import vn.ishare.topic.entity.Tag;
/** Required DB writes and cache publication are separated by the commit boundary. */
@Service
public class TrendingRecomputeService {
 private final PostTrendingStatRepository postsRepo;private final TopicTrendingStatRepository topicsRepo;private final TagTrendingStatRepository tagsRepo;
 private final DiscoveryPostPort posts;private final DiscoveryTopicPort topics;private final DiscoveryInteractionPort interactions;
 private final TrendingProjectionReader reader;private final TrendingScoreCalculator math;private final TrendingSnapshotCache cache;private final EntityManager em;private final Clock clock;
 public TrendingRecomputeService(PostTrendingStatRepository p,TopicTrendingStatRepository t,TagTrendingStatRepository g,DiscoveryPostPort posts,DiscoveryTopicPort topics,DiscoveryInteractionPort interactions,TrendingProjectionReader reader,TrendingScoreCalculator math,TrendingSnapshotCache cache,EntityManager em,Clock clock){
  this.postsRepo=p;this.topicsRepo=t;this.tagsRepo=g;this.posts=posts;this.topics=topics;this.interactions=interactions;this.reader=reader;this.math=math;this.cache=cache;this.em=em;this.clock=clock;
 }
 @Transactional(isolation=Isolation.REPEATABLE_READ)
 public void recomputePosts(){
  Instant now=clock.instant();var activities=posts.loadPostTrendingActivities(now.minus(Duration.ofDays(28)));var entries=new ArrayList<Entry>();
  for(int start=0;start<activities.size();start+=200){
   var page=activities.subList(start,Math.min(start+200,activities.size()));var ids=page.stream().map(a->a.postId()).toList();
   var batch=reader.load(ids);var bookmarks=interactions.countActiveBookmarksByPostIds(ids,null);
   for(var a:page)if(reader.visible(batch,a.postId(),now,true)){
    double score=math.postScore(a.publishedAt(),now,a.upvotes(),a.comments(),bookmarks.getOrDefault(a.postId(),0L));
    if(score>0)entries.add(new Entry(a.postId(),score,0,"",a.publishedAt()));
   }
  }
  entries.sort(Comparator.comparingDouble(Entry::score).reversed().thenComparing(Entry::publishedAt,Comparator.reverseOrder()).thenComparing(Entry::id,Comparator.reverseOrder()));
  postsRepo.deleteAllInBatch();postsRepo.flush();
  for(var entry:entries)em.persist(PostTrendingStat.create(em.getReference(Post.class,entry.id()),entry.score(),now));
  em.flush();afterCommit(()->cache.publish(Kind.POST,now,entries));
 }
 @Transactional(isolation=Isolation.REPEATABLE_READ)
 public void recomputeTaxonomy(){
  Instant now=clock.instant(),since=now.minus(Duration.ofDays(7));var activities=posts.loadTaxonomyWindowActivities(since,now);
  Map<Long,long[]> topicTotals=new HashMap<>(),tagTotals=new HashMap<>();
  Map<Long,String> topicNames=new HashMap<>(),tagNames=new HashMap<>();
  for(int start=0;start<activities.size();start+=200){
   var page=activities.subList(start,Math.min(start+200,activities.size()));var ids=page.stream().map(a->a.postId()).toList();
   var batch=reader.load(ids);var bookmarks=interactions.countActiveBookmarksByPostIds(ids,since,now);
   var postTopics=topics.findTopicsForPosts(ids);var postTags=topics.findTagsForPosts(ids);
   Set<Long> tagIds=new HashSet<>();postTags.values().forEach(v->v.forEach(t->tagIds.add(t.id())));
   Set<Long> active=new HashSet<>();var allIds=new ArrayList<>(tagIds);
   for(int n=0;n<allIds.size();n+=200)active.addAll(topics.findActiveTags(allIds.subList(n,Math.min(n+200,allIds.size()))).keySet());
   for(var a:page)if(reader.visible(batch,a.postId(),now,false)){
    long newPost=a.publishedAt().isBefore(since)?0:1;
    int score=math.taxonomyScore(newPost,a.upvotes(),a.comments(),bookmarks.getOrDefault(a.postId(),0L));
    if(score==0)continue;
    for(var t:postTopics.getOrDefault(a.postId(),List.of())){add(topicTotals,t.id(),score,newPost);topicNames.put(t.id(),t.name());}
    for(var t:postTags.getOrDefault(a.postId(),List.of()))if(active.contains(t.id())){add(tagTotals,t.id(),score,newPost);tagNames.put(t.id(),t.name());}
   }
  }
  var topicEntries=taxonomyEntries(topicTotals,topicNames);var tagEntries=taxonomyEntries(tagTotals,tagNames);
  topicsRepo.deleteAllInBatch();tagsRepo.deleteAllInBatch();em.flush();
  for(var e:topicEntries)em.persist(TopicTrendingStat.create(em.getReference(Topic.class,e.id()),Math.toIntExact((long)e.score()),e.newPostCount(),now));
  for(var e:tagEntries)em.persist(TagTrendingStat.create(em.getReference(Tag.class,e.id()),Math.toIntExact((long)e.score()),e.newPostCount(),now));
  em.flush();afterCommit(()->cache.publishTaxonomy(now,topicEntries,tagEntries));
 }
 private void add(Map<Long,long[]> totals,long id,long score,long count){var value=totals.computeIfAbsent(id,k->new long[2]);value[0]=Math.addExact(value[0],score);value[1]=Math.addExact(value[1],count);}
 public List<Entry> taxonomyEntries(Map<Long,long[]> totals,Map<Long,String> names){
  var rows=new ArrayList<Entry>();totals.forEach((id,value)->rows.add(new Entry(id,Math.toIntExact(value[0]),Math.toIntExact(value[1]),names.get(id),Instant.EPOCH)));
  rows.sort((a,b)->{int c=Double.compare(b.score(),a.score());if(c==0)c=Integer.compare(b.newPostCount(),a.newPostCount());if(c==0)c=math.compareNames(a.name(),b.name());if(c==0)c=Long.compare(a.id(),b.id());return c;});return rows;
 }
 private static void afterCommit(Runnable action){TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){public void afterCommit(){action.run();}});}
}
