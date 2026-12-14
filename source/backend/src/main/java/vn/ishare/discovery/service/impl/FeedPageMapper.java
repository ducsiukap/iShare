package vn.ishare.discovery.service.impl;
import java.util.*;import org.springframework.stereotype.Component;
import vn.ishare.discovery.dto.response.PostCardView;
import vn.ishare.post.dto.internal.PostDiscoveryData.PostRow;
import vn.ishare.user.dto.internal.DiscoveryAuthor;import vn.ishare.group.dto.internal.DiscoveryGroupData;
@Component
public class FeedPageMapper {
 private final TrendingProjectionReader cards;
 public FeedPageMapper(TrendingProjectionReader cards){this.cards=cards;}
 public List<PostCardView> cards(List<PostRow> rows,Map<Long,DiscoveryAuthor> authors,Map<Long,DiscoveryGroupData> groups){
  var indexed=new HashMap<Long,PostRow>();rows.forEach(r->indexed.put(r.id(),r));
  var ids=rows.stream().map(PostRow::id).toList();var values=cards.cards(new TrendingProjectionReader.Batch(indexed,authors,groups),ids);
  return ids.stream().map(values::get).toList();
 }
}
