package vn.ishare.user.dto.internal;
import java.util.List;
public record UserIdPage(List<LifecycleCycle> items,Long nextId){public UserIdPage{items=List.copyOf(items);}}
