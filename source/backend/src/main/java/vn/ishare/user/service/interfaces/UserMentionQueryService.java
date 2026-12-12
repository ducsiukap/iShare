package vn.ishare.user.service.interfaces;

import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.discovery.dto.response.MentionSuggestionView;

public interface UserMentionQueryService {

	List<MentionSuggestionView> suggest(
		CurrentUser actor,
		@Nullable String query,
		@Nullable Long groupId,
		int limit);
}
