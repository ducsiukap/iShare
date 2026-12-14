package vn.ishare.discovery.dto.response;
import java.util.List;import vn.ishare.user.dto.response.UserSuggestion;
public record SuggestResult(List<UserSuggestion> users,List<TagSuggestion> tags,List<TopicSuggestion> topics,List<GroupSuggestion> groups) {
 public SuggestResult {users=List.copyOf(users);tags=List.copyOf(tags);topics=List.copyOf(topics);groups=List.copyOf(groups);}
 public SuggestResult(List<UserSuggestion> users){this(users,List.of(),List.of(),List.of());}
}
