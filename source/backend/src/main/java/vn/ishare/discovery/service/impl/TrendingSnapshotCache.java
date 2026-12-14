package vn.ishare.discovery.service.impl;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
/** One-instance immutable three-run history; callers publish only after DB commit. */
@Component
public class TrendingSnapshotCache {
 public enum Kind { POST, TOPIC, TAG }
 public record Entry(long id,double score,int newPostCount,String name,Instant publishedAt){}
 public record Snapshot(String id,Instant computedAt,List<Entry> entries){
  public Snapshot {entries=List.copyOf(entries);}
 }
 private final Map<Kind,Deque<Snapshot>> runs=new EnumMap<>(Kind.class);
 public synchronized Snapshot publish(Kind kind,Instant now,List<Entry> entries){
  var snapshot=new Snapshot(UUID.randomUUID().toString(),now,entries);
  var history=runs.computeIfAbsent(kind,k->new ArrayDeque<>());
  history.addFirst(snapshot);while(history.size()>3)history.removeLast();return snapshot;
 }
 public synchronized void publishTaxonomy(Instant now,List<Entry> topics,List<Entry> tags){publish(Kind.TOPIC,now,topics);publish(Kind.TAG,now,tags);}
 public synchronized Optional<Snapshot> latest(Kind kind){var history=runs.get(kind);return history==null?Optional.empty():Optional.ofNullable(history.peekFirst());}
 public synchronized Optional<Snapshot> find(Kind kind,String id){var history=runs.get(kind);return history==null?Optional.empty():history.stream().filter(s->s.id().equals(id)).findFirst();}
 public synchronized Snapshot seedIfAbsent(Kind kind,Supplier<Snapshot> seed){
  var existing=latest(kind);if(existing.isPresent())return existing.get();
  var snapshot=seed.get();return publish(kind,snapshot.computedAt(),snapshot.entries());
 }
}
