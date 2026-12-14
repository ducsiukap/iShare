package vn.ishare.discovery.service.impl;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;
import vn.ishare.discovery.spi.*;
import vn.ishare.discovery.dto.response.*;
import vn.ishare.post.dto.internal.PostDiscoveryData.PostRow;
import vn.ishare.post.text.PostContentTextExtractor;
import vn.ishare.user.dto.internal.DiscoveryAuthor;
import vn.ishare.group.dto.internal.DiscoveryGroupData;
/** Batch joins through owner ports; one strict public Trending policy, no privileged bypass. */
@Component
public class TrendingProjectionReader {
 private final DiscoveryPostPort posts;private final DiscoveryUserPort users;private final DiscoveryGroupPort groups;private final DiscoveryTopicPort topics;
 public TrendingProjectionReader(DiscoveryPostPort posts,DiscoveryUserPort users,DiscoveryGroupPort groups,DiscoveryTopicPort topics){this.posts=posts;this.users=users;this.groups=groups;this.topics=topics;}
 public record Batch(Map<Long,PostRow> rows,Map<Long,DiscoveryAuthor> authors,Map<Long,DiscoveryGroupData> groups){}
 public Batch load(List<Long> ids){
  var rows=new HashMap<Long,PostRow>();for(var row:posts.findCardsByIds(ids,null))rows.put(row.id(),row);
  var authorIds=rows.values().stream().map(PostRow::authorId).distinct().toList();
  var groupIds=rows.values().stream().map(PostRow::groupId).filter(Objects::nonNull).distinct().toList();
  return new Batch(Map.copyOf(rows),users.findAuthors(authorIds),groups.findGroupMeta(groupIds));
 }
 public boolean visible(Batch batch,long id,Instant now,boolean ageRestricted){
  var row=batch.rows().get(id);if(row==null||!row.publishState().equals("PUBLISHED")||!row.modState().equals("NORMAL")||row.removedFromGroup()||row.permanentlyDeleted()||row.publishedAt().isAfter(now))return false;
  if(ageRestricted&&row.publishedAt().isBefore(now.minus(Duration.ofDays(28))))return false;
  var author=batch.authors().get(row.authorId());if(author==null||!Set.of("ACTIVE","BANNED").contains(author.status()))return false;
  if(row.groupId()!=null){var group=batch.groups().get(row.groupId());if(group==null||group.deleted()||group.modState().equals("HIDDEN")||!group.privacy().equals("PUBLIC"))return false;}
  return true;
 }
 public Map<Long,PostCardView> cards(Batch batch,List<Long> ids){
  var topicMap=topics.findTopicsForPosts(ids);var tagMap=topics.findTagsForPosts(ids);
  var allTagIds=tagMap.values().stream().flatMap(Collection::stream).map(t->t.id()).distinct().toList();
  var activeTags=new HashSet<Long>();
  for(int start=0;start<allTagIds.size();start+=200)activeTags.addAll(topics.findActiveTags(allTagIds.subList(start,Math.min(start+200,allTagIds.size()))).keySet());
  var result=new HashMap<Long,PostCardView>();
  for(long id:ids){
   var row=batch.rows().get(id);var author=batch.authors().get(row.authorId());
   PublicAuthorView publicAuthor=row.anonymous()?null:new PublicAuthorView(author.id(),Objects.requireNonNullElse(author.username(),""),Objects.requireNonNullElse(author.displayName(),author.username()),author.avatarUrl(),author.status().equals("BANNED"));
   var group=row.groupId()==null?null:batch.groups().get(row.groupId());
   String text=PostContentTextExtractor.extractPlainText(row.content());
   if(text.length()>150){int end=text.lastIndexOf(' ',150);text=text.substring(0,end>0?end:150)+"…";}
   result.put(id,new PostCardView(id,row.title(),text,publicAuthor,row.publishedAt(),row.gradeLevel(),group==null?null:new GroupLinkView(group.id(),group.name()),
    topicMap.getOrDefault(id,List.of()).stream().map(t->new TopicLinkView(t.id(),t.name())).toList(),
    tagMap.getOrDefault(id,List.of()).stream().filter(t->activeTags.contains(t.id())).map(t->t.name()).toList(),row.upvoteCount(),row.commentCount()));
  }
  return result;
 }
}
