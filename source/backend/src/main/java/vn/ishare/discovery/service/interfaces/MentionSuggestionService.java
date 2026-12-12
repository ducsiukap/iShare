package vn.ishare.discovery.service.interfaces;

import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.discovery.dto.response.MentionSuggestionView;

public interface MentionSuggestionService {

	List<MentionSuggestionView> suggest(
		CurrentUser actor,
		@Nullable String query,
		@Nullable String contextKind,
		@Nullable Long postId,
		@Nullable Long groupId);
}
