package vn.ishare.discovery.dto.response;
import java.util.List;
import org.jspecify.annotations.Nullable;
public record CursorPage<T>(List<T> items,@Nullable String nextCursor) {
 public CursorPage {items=List.copyOf(items);}
}
