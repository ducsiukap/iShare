package vn.ishare.post.dto.response;
import java.time.Instant;
import java.util.List;
public record ProfilePostPage(List<Item> items, String nextCursor) {
 public record Item(long id, String title, String publishState, Instant createdAt) {}
}
